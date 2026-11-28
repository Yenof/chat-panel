package com.chatpanel;

import net.runelite.client.ui.ColorScheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A text box (plus channel picker) shown under the chat tabs. Pressing Enter sends the
 * typed text to the game on the selected channel. The channel follows the selected tab
 * (Public, Friends, Clan, Private, or a split PM tab) and can be changed by hand.
 */
public class ChatInputBar extends JPanel {

    /** OSRS caps chat and private messages at 80 characters. */
    static final int MAX_MESSAGE_LENGTH = 80;
    private static final int HISTORY_SIZE = 25;
    /** Minimum time between sends, so held or repeated Enter presses can't flood chat. */
    private static final long SEND_COOLDOWN_MS = 1000;

    public enum Channel {
        // mode / clanType are the CHAT_SEND (script 5517) arguments.
        PUBLIC("Public", 0, 0),
        FRIENDS("Friends", 2, 0),
        CLAN("Clan", 3, 0),
        GUEST_CLAN("Guest clan", 4, 0),
        GROUP("Group (GIM)", 3, 1),
        PRIVATE("PM", -1, -1);

        final String label;
        final int mode;
        final int clanType;

        Channel(String label, int mode, int clanType) {
            this.label = label;
            this.mode = mode;
            this.clanType = clanType;
        }
    }

    public interface ChatSender {
        /** Called on the Swing thread. {@code target} is only set for {@link Channel#PRIVATE}. */
        void send(Channel channel, String target, String text);
    }

    private final ChatSender sender;
    private final Supplier<String> lastPmPartner;
    private final JComboBox<Channel> channelBox = new JComboBox<>(Channel.values());
    private final JTextField field = new JTextField();
    private final List<String> history = new ArrayList<>();
    private int historyIndex = -1;
    private long lastSendMillis;
    private Timer errorTimer;

    /** Set when this bar belongs to a split PM tab; PMs then always go to that player. */
    private String fixedPmTarget;

    public ChatInputBar(ChatSender sender, Supplier<String> lastPmPartner) {
        this.sender = sender;
        this.lastPmPartner = lastPmPartner;

        setLayout(new BorderLayout(4, 0));
        setBorder(new EmptyBorder(3, 0, 3, 0));
        setBackground(ColorScheme.DARK_GRAY_COLOR);

        channelBox.setFocusable(false);
        channelBox.setToolTipText("Channel your message is sent to");
        channelBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                Channel c = (Channel) value;
                if (c == Channel.PRIVATE) {
                    String target = pmTarget();
                    setText(target == null ? "PM (no one yet)" : "PM: " + target);
                } else if (c != null) {
                    setText(c.label);
                }
                return this;
            }
        });

        ((AbstractDocument) field.getDocument()).setDocumentFilter(new LengthFilter());
        field.setToolTipText("Type and press Enter to send to the selected channel. Up/Down for history.");
        field.addActionListener(e -> submit());
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP) {
                    browseHistory(1);
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_DOWN) {
                    browseHistory(-1);
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    field.setText("");
                    historyIndex = -1;
                }
            }
        });

        add(channelBox, BorderLayout.WEST);
        add(field, BorderLayout.CENTER);
    }

    /** Point the bar at the channel matching a tab. Tabs without a channel (All, Game, ...) keep the current choice. */
    public void followTab(String tabTitle, boolean isPmTab) {
        if (tabTitle == null) {
            return;
        }
        if (isPmTab) {
            fixedPmTarget = tabTitle;
            channelBox.setSelectedItem(Channel.PRIVATE);
            channelBox.repaint();
            return;
        }
        fixedPmTarget = null;
        switch (tabTitle) {
            case "Public":
                channelBox.setSelectedItem(Channel.PUBLIC);
                break;
            case "Friends":
                channelBox.setSelectedItem(Channel.FRIENDS);
                break;
            case "Clan":
                Channel current = (Channel) channelBox.getSelectedItem();
                if (current != Channel.CLAN && current != Channel.GUEST_CLAN && current != Channel.GROUP) {
                    channelBox.setSelectedItem(Channel.CLAN);
                }
                break;
            case "Private":
                channelBox.setSelectedItem(Channel.PRIVATE);
                break;
            default:
                break;
        }
        channelBox.repaint();
    }

    /** Refresh the "PM: name" label after a new PM arrives. */
    public void refreshPmLabel() {
        channelBox.repaint();
    }

    public void focusInput() {
        field.requestFocusInWindow();
    }

    private String pmTarget() {
        if (fixedPmTarget != null) {
            return fixedPmTarget;
        }
        String last = lastPmPartner.get();
        return last == null || last.isEmpty() ? null : last;
    }

    private void submit() {
        // Not trimmed: the game lets you send a message that is only spaces, so this does too.
        String text = field.getText();
        if (text.isEmpty()) {
            return;
        }
        String original = text;
        Channel channel = (Channel) channelBox.getSelectedItem();
        // Same one-off prefixes as the in-game chatbox: / friends, // clan, /// guest clan, //// group.
        int slashes = 0;
        while (slashes < text.length() && slashes < 4 && text.charAt(slashes) == '/') {
            slashes++;
        }
        if (slashes > 0 && text.length() > slashes) {
            channel = slashes == 1 ? Channel.FRIENDS : slashes == 2 ? Channel.CLAN : slashes == 3 ? Channel.GUEST_CLAN : Channel.GROUP;
            text = text.substring(slashes);
        }
        if (channel == null || text.isEmpty()) {
            return;
        }
        String target = null;
        if (channel == Channel.PRIVATE) {
            target = pmTarget();
            if (target == null) {
                flashError("No one to PM yet: open a PM tab or wait for a message");
                return;
            }
        }

        long now = System.currentTimeMillis();
        if (now - lastSendMillis < SEND_COOLDOWN_MS) {
            flashError("Sending too fast, wait a moment");
            return;
        }
        lastSendMillis = now;
        sender.send(channel, target, text);

        history.remove(original);
        history.add(0, original);
        if (history.size() > HISTORY_SIZE) {
            history.remove(history.size() - 1);
        }
        historyIndex = -1;
        field.setText("");
    }

    private void browseHistory(int direction) {
        if (history.isEmpty()) {
            return;
        }
        historyIndex = Math.max(-1, Math.min(history.size() - 1, historyIndex + direction));
        field.setText(historyIndex == -1 ? "" : history.get(historyIndex));
    }

    private void flashError(String message) {
        if (errorTimer == null) {
            Color normal = field.getBackground();
            String tip = field.getToolTipText();
            errorTimer = new Timer(2000, e -> {
                field.setBackground(normal);
                field.setToolTipText(tip);
            });
            errorTimer.setRepeats(false);
        }
        field.setBackground(new Color(120, 30, 30));
        field.setToolTipText(message);
        errorTimer.restart();
    }

    private static class LengthFilter extends DocumentFilter {
        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr) throws BadLocationException {
            replace(fb, offset, 0, string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
            if (text == null) {
                super.replace(fb, offset, length, null, attrs);
                return;
            }
            text = text.replace('\n', ' ').replace('\r', ' ');
            int room = MAX_MESSAGE_LENGTH - (fb.getDocument().getLength() - length);
            if (room <= 0) {
                return;
            }
            if (text.length() > room) {
                text = text.substring(0, room);
            }
            super.replace(fb, offset, length, text, attrs);
        }
    }
}
