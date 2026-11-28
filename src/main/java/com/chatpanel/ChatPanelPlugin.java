package com.chatpanel;

import com.google.inject.Provides;
import net.runelite.api.*;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.client.config.ChatColorConfig;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.events.ConfigChanged;
import javax.inject.Inject;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@PluginDescriptor(
        name = "Chat Panel",
        description = "Displays chat messages in a pop out window or the side panel",
        tags = {"chat", "panel", "window", "messages", "font", "size", "style", "private", "accessibility", "copy", "pop out", "export", "custom", "combat", "text", "log"}
)
public class ChatPanelPlugin extends Plugin
{
    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private ChatPanelConfig config;

    @Inject
    private Client client;

    private ChatPanelSidebar chatPanelSidebar;
    private NavigationButton navButton;
    @Inject
    private PluginManager pluginManager;
    @Inject
    private ChatColorConfig chatColorConfig;
    @Provides
    ChatPanelConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(ChatPanelConfig.class);
    }

    @Override
    protected void startUp()
    {
        chatPanelSidebar = new ChatPanelSidebar(config, client, chatColorConfig);
        if (!config.hideSidebarIcon()) {
            navBuilder();
        }
    }

    @Override
    protected void shutDown()
    {
        if (navButton != null){
        clientToolbar.removeNavigation(navButton);}
        chatPanelSidebar.closePopout();
    }

    private void navBuilder (){
        final BufferedImage icon = ImageUtil.loadImageResource(getClass(), "/ChatPanelimg.png");
        navButton = NavigationButton.builder()
                .tooltip("Chat Panel")
                .icon(icon)
                .priority(config.iconPosition())
                .panel(chatPanelSidebar)
                .build();
        clientToolbar.addNavigation(navButton);
        displayUpdateMessage();
    }

    private static final double CURRENT_VERSION = 2.4;
    private void displayUpdateMessage()
    {
        double lastVersionShown = config.getVersion();
        String name = "Update";
        String updateMessage = "<img=3> Chat Panel has received an update!\nIt can now use colors chosen in RuneLite's <col=00E7FF>Chat Color</col> plugin and display account type icons!\n'Client Chat Colors' can be turned on in the General config section. (more info in Chat Panel's ReadMe)";
        String timestamp = getCurrentTimestamp();
        String eventName = "UPDATE_MESSAGE";

        if (lastVersionShown == 0){
            config.setVersion(CURRENT_VERSION);
            if (config.showPublicChat()) {
                chatPanelSidebar.addPublicChatMessage("", "", "Welcome to Chat Panel!   :)\nThere are many config options waiting for you in Configuration > Chat Panel.", eventName);
            }
        } else {
            if (lastVersionShown < CURRENT_VERSION)
            {
                config.setVersion(CURRENT_VERSION);
                if (config.showAllChat()) {
                    chatPanelSidebar.addAllChatMessage(timestamp, name, updateMessage, eventName);
                }
                if (config.showGameChat()) {
                    chatPanelSidebar.addGameChatMessage(timestamp, name, updateMessage, eventName);
                }
                if (config.showPublicChat()) {
                    chatPanelSidebar.addPublicChatMessage(timestamp, name, updateMessage, eventName);
                }
                if (config.showCustomChat()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, name, updateMessage, eventName);
                }
                if (config.showCustom2Chat()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, name, updateMessage, eventName);
                }
                if (config.showCustom3Chat()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, name, updateMessage, eventName);
                }
            }
            //I think I only need this for testing and mistakes.
            if (lastVersionShown > CURRENT_VERSION)
            {
                config.setVersion(CURRENT_VERSION);
            }
        }
    }
    @Subscribe
    public void onChatMessage(ChatMessage event) {
        String cleanedName =  event.getName().replace('\u00A0', ' ');
        String cleanedMessage = event.getType() == ChatMessageType.DIALOG ? cleanDialogMessage(event.getMessage()) : cleanString(event.getMessage());
        String timestamp = getCurrentTimestamp();
        String eventName = event.getType().name();
        String privateName = event.getName().replace("[", "").replace("]", "").replace('\u00A0', ' ').trim();

        switch (event.getType()) {
            case PUBLICCHAT:
            case MODCHAT:
                if (config.showPublicChat()) {
                    chatPanelSidebar.addPublicChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case PRIVATECHAT:
            case MODPRIVATECHAT:
            case PRIVATECHATOUT:
                if (config.showPrivateChat() || config.splitPMs()) {
                    if (!chatPanelSidebar.privateChatNames.contains(privateName)) {
                        chatPanelSidebar.privateChatNames.add(privateName); }
                    chatPanelSidebar.addPrivateChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case LOGINLOGOUTNOTIFICATION:
                if ((config.showPrivateChat() || config.splitPMs()) && config.loginLogoutNotification()){
                    cleanedName = "";
                    chatPanelSidebar.addPrivateChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case CLAN_CHAT:
            case CLAN_MESSAGE:
            case CLAN_GUEST_MESSAGE:
            case CLAN_GIM_CHAT:
            case CLAN_GIM_MESSAGE:
            case CLAN_GUEST_CHAT:
            case CHALREQ_CLANCHAT:
                if (config.showClanChat()) {
                    chatPanelSidebar.addClanChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case FRIENDSCHAT:
            case CHALREQ_FRIENDSCHAT:
            case FRIENDSCHATNOTIFICATION:
                if (config.showFriendsChat()) {
                    chatPanelSidebar.addFriendsChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case BROADCAST:
                cleanedMessage = cleanedMessage.contains("|") ? cleanedMessage.substring(0, cleanedMessage.lastIndexOf('|')) : cleanedMessage;
            case GAMEMESSAGE:
            case MESBOX:
            case ENGINE:
            case NPC_EXAMINE:
            case SPAM:
                if (config.hideSpam()) break;
            case DIALOG:
            case DIDYOUKNOW:
            case NPC_SAY:
            case ITEM_EXAMINE:
            case OBJECT_EXAMINE:
            case WELCOME:
            case TRADE:
            case TRADE_SENT:
            case TRADEREQ:
            case CONSOLE:
            case MODAUTOTYPER:
            case CHALREQ_TRADE:
            case IGNORENOTIFICATION:
            case FRIENDNOTIFICATION:
                if (config.showGameChat()) {
                    chatPanelSidebar.addGameChatMessage(timestamp, cleanedName, cleanedMessage, eventName);}
                break;
            case UNKNOWN:
        }
        if (config.showAllChat()) {
            chatPanelSidebar.addAllChatMessage(timestamp, cleanedName, cleanedMessage, eventName);
        }
        if (config.showCustomChat() || config.showCustom2Chat() || config.showCustom3Chat()) {
            onCustomChatMessage(event, cleanedName, cleanedMessage, timestamp, eventName);
        }
    }
    private void onCustomChatMessage(ChatMessage event, String cleanedName, String cleanedMessage, String timestamp, String eventName) {
        String identifier = getIdentifier(cleanedName, event);
        switch (event.getType()) {
            case PUBLICCHAT:
                if (config.showCustomChat() && config.CustomPublicChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2PublicChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3PublicChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case MODCHAT:
                if (config.showCustomChat() && config.CustomModChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ModChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ModChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case PRIVATECHAT:
                if (config.showCustomChat() && config.CustomPrivateChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2PrivateChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3PrivateChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case MODPRIVATECHAT:
                if (config.showCustomChat() && config.CustomModPrivateChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ModPrivateChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ModPrivateChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case LOGINLOGOUTNOTIFICATION:
                if (config.showCustomChat() && config.CustomLoginLogoutEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2LoginLogoutEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3LoginLogoutEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_CHAT:
                if (config.showCustomChat() && config.CustomClanChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_MESSAGE:
                if (config.showCustomChat() && config.CustomClanMessageEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanMessageEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanMessageEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_GUEST_MESSAGE:
                if (config.showCustomChat() && config.CustomClanGuestMessageEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanGuestMessageEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanGuestMessageEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_GIM_CHAT:
                if (config.showCustomChat() && config.CustomClanGimChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanGimChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanGimChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_GIM_MESSAGE:
                if (config.showCustomChat() && config.CustomClanGimMessageEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanGimMessageEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanGimMessageEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CLAN_GUEST_CHAT:
                if (config.showCustomChat() && config.CustomClanGuestChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ClanGuestChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ClanGuestChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CHALREQ_CLANCHAT:
                if (config.showCustomChat() && config.CustomChalreqClanChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ChalreqClanChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ChalreqClanChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case PRIVATECHATOUT:
                if (config.showCustomChat() && config.CustomPrivateChatoutEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2PrivateChatoutEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3PrivateChatoutEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case FRIENDSCHAT:
                if (config.showCustomChat() && config.CustomFriendsChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2FriendsChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3FriendsChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CHALREQ_FRIENDSCHAT:
                if (config.showCustomChat() && config.CustomChalreqFriendsChatEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ChalreqFriendsChatEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ChalreqFriendsChatEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case FRIENDSCHATNOTIFICATION:
                if (config.showCustomChat() && config.CustomFriendsChatNotificationEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2FriendsChatNotificationEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3FriendsChatNotificationEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case BROADCAST:
                if (config.showCustomChat() && config.CustomBroadcastEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2BroadcastEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3BroadcastEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case DIDYOUKNOW:
                if (config.showCustomChat() && config.CustomDidYouKnowEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2DidYouKnowEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3DidYouKnowEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case GAMEMESSAGE:
                if (config.showCustomChat() && config.CustomGameMessageEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2GameMessageEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3GameMessageEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case ENGINE:
                if (config.showCustomChat() && config.CustomEngineEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2EngineEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3EngineEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case MESBOX:
                if (config.showCustomChat() && config.CustomMesboxEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2MesboxEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3MesboxEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case NPC_EXAMINE:
                if (config.showCustomChat() && config.CustomNpcExamineEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2NpcExamineEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3NpcExamineEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case NPC_SAY:
                if (config.showCustomChat() && config.CustomNpcSayEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2NpcSayEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3NpcSayEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case SPAM:
                if (config.showCustomChat() && config.CustomSpamEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2SpamEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3SpamEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case DIALOG:
                if (config.showCustomChat() && config.CustomDialogEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2DialogEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3DialogEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case ITEM_EXAMINE:
                if (config.showCustomChat() && config.CustomItemExamineEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ItemExamineEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ItemExamineEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case OBJECT_EXAMINE:
                if (config.showCustomChat() && config.CustomObjectExamineEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ObjectExamineEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ObjectExamineEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case WELCOME:
                if (config.showCustomChat() && config.CustomWelcomeEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2WelcomeEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3WelcomeEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case TRADE:
                if (config.showCustomChat() && config.CustomTradeEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2TradeEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3TradeEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case TRADE_SENT:
                if (config.showCustomChat() && config.CustomTradeSentEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2TradeSentEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3TradeSentEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case TRADEREQ:
                if (config.showCustomChat() && config.CustomTradeReqEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2TradeReqEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3TradeReqEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CONSOLE:
                if (config.showCustomChat() && config.CustomConsoleEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ConsoleEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ConsoleEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case MODAUTOTYPER:
                if (config.showCustomChat() && config.CustomModAutoTyperEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ModAutoTyperEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ModAutoTyperEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case CHALREQ_TRADE:
                if (config.showCustomChat() && config.CustomChalreqTradeEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2ChalreqTradeEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3ChalreqTradeEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case IGNORENOTIFICATION:
                if (config.showCustomChat() && config.CustomIgnoreNotificationEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2IgnoreNotificationEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3IgnoreNotificationEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case FRIENDNOTIFICATION:
                if (config.showCustomChat() && config.CustomFriendNotificationEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2FriendNotificationEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3FriendNotificationEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
            case UNKNOWN:
                if (config.showCustomChat() && config.CustomUnknownEnabled()) {
                    chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom2Chat() && config.Custom2UnknownEnabled()) {
                    chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                if (config.showCustom3Chat() && config.Custom3UnknownEnabled()) {
                    chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : cleanedName, cleanedMessage, eventName);
                }
                break;
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied hitsplatApplied) {
        if (config.showCombatTab() || config.CustomCombatEnabled() || config.Custom2CombatEnabled() || config.Custom3CombatEnabled())
        {
            if (hitsplatApplied.getHitsplat().isMine() || !config.onlyshowMyHitsplats())
            {
            String attacker = (hitsplatApplied.getHitsplat().isMine() && hitsplatApplied.getActor() != client.getLocalPlayer()) ? client.getLocalPlayer().getName() : null;
            String defenderName = getDefenderName(hitsplatApplied.getActor());
            String attackerName = (attacker != null) ? attacker : defenderName;
            if (defenderName == "null"){
                defenderName = "Unknown";
            }
            Hitsplat hitsplat = hitsplatApplied.getHitsplat();
            int hitsplatType = hitsplat.getHitsplatType();
            if (hitsplat.getAmount() == 0 && config.hidezerodamageHitsplats()) {
                return;
            }
            String adjective = "hit";

            int damageAmount = hitsplat.getAmount();
            String eventName;
               if (hitsplatType == 4 || hitsplatType == 5 || hitsplatType == 65) {
                    eventName = "COMBAT_POISON";
                    switch (hitsplatType){
                        case 65:
                            adjective = "poisoned";
                            break;
                        case 5:
                            adjective = "venomed";
                            break;
                        case 4:
                            adjective = "diseased";
                            break;
                    }
                } else if (hitsplatType == 43 || hitsplatType == 44 || hitsplatType == 45 || hitsplatType == 46 || hitsplatType == 47 || hitsplatType == 55) {
                    eventName = "COMBAT_MAX";
                    adjective = "critical hit";
                } else if (hitsplatType == 6 || hitsplatType == 72) {
                    eventName = "COMBAT_HEAL";
                    adjective = hitsplatType == 6 ? "healed" : "sanity restored";
                } else if (hitsplatType == 0 || hitsplatType == 60 || hitsplatType == 71 || hitsplatType == 73 ) {
                    eventName = "COMBAT_DRAIN";
                    switch (hitsplatType){
                        case 0:
                            adjective = "corrupted";
                            break;
                        case 60:
                            adjective = "prayer drained";
                            break;
                        case 71:
                            adjective = "sanity drained";
                            break;
                        case 73:
                            adjective = "doomed";
                    }
                } else if (hitsplatType == 67 || hitsplatType == 74) {
                    eventName = "COMBAT_BURN";
                    adjective = hitsplatType == 74 ?  "burned" : "bled";
                } else if (hitsplatType == 76) {
                   eventName = "COMBAT_CHILL";
                   adjective = "chilled";
                } else {
                    eventName = "COMBAT";
                    adjective = "hit";
                }
            String identifier = "Combat";
            String timestamp = getCurrentTimestamp();
            String combatMessage = (attacker == null) ? defenderName  + " " + (adjective.equals("bled") ? "" : "was ") + adjective +  " for: " +damageAmount
                    : attackerName + " " + adjective + " " + defenderName + " for: " + damageAmount;
            if (hitsplatType == 12 || hitsplatType == 13) {
                    eventName = "COMBAT_BLOCK";
                if (defenderName == "Boat"){
                    attacker = null;
                    attackerName = "Boat";
                }
                    combatMessage = (attacker != null) ? defenderName + " blocked " + attackerName : attackerName + " blocked";
                }
            if (config.legacyCombat()){
                    combatMessage = (attacker == null) ? defenderName + " was hit for: " + damageAmount : attackerName + " hit " + defenderName + " for: " + damageAmount;
            }
            if (config.showCombatTab()) {
            chatPanelSidebar.addCombatMessage(timestamp, (config.identifierC()) ? "Combat" : "", combatMessage, eventName);
            }
            if (config.showCustomChat() && config.CustomCombatEnabled()) {
                chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : "", combatMessage, eventName);
            }
            if (config.showCustom2Chat() && config.Custom2CombatEnabled()) {
                chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : "", combatMessage, eventName);
            }
            if (config.showCustom3Chat() && config.Custom3CombatEnabled()) {
                chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : "", combatMessage, eventName);
            }
        }}
    }

    private String getDefenderName(Actor actor) {
        if (actor instanceof NPC) {
            int id = ((NPC) actor).getId();

            if (id >= 15185 && id <= 15189) return "Boat";
            if (id >= 11404 && id <= 11425) return "Barrier";
        }
        return actor.getName();
    }

    @Subscribe
    public void onActorDeath(ActorDeath actorDeath) {
        Actor actor = actorDeath.getActor();
        String actorName = actor.getName();

        String identifier = "Death";
        String eventName = "DEATH";
        String timestamp = getCurrentTimestamp();
        String deathMessage = actorName + " died.";

        if (config.showCombatTab() && config.displayDeaths()) {
            chatPanelSidebar.addCombatMessage(timestamp, (config.identifierC()) ? "Death" : "", deathMessage, eventName);
        }
        if (config.showCustomChat() && config.CustomDeathEnabled()) {
            chatPanelSidebar.addCustomChatMessage(timestamp, config.identifier1() ? identifier : "", deathMessage, eventName);
        }
        if (config.showCustom2Chat() && config.Custom2DeathEnabled()) {
            chatPanelSidebar.addCustom2ChatMessage(timestamp, config.identifier2() ? identifier : "", deathMessage, eventName);
        }
        if (config.showCustom3Chat() && config.Custom3DeathEnabled()) {
            chatPanelSidebar.addCustom3ChatMessage(timestamp, config.identifier3() ? identifier : "", deathMessage, eventName);
        }
    }

    private String getIdentifier(String cleanedName, ChatMessage event) {
        switch (event.getType()) {
            case PUBLICCHAT:
                return "Public - " + cleanedName;
            case MODCHAT:
                return "ModChat - " + cleanedName;
            case PRIVATECHAT:
                return "Private - " + cleanedName;
            case MODPRIVATECHAT:
                return "ModPrivate - " + cleanedName;
            case LOGINLOGOUTNOTIFICATION:
                return "Logged" + cleanedName;
            case CLAN_CHAT:
                return "Clan - " + cleanedName;
            case CLAN_MESSAGE:
                return "Clan Msg" + cleanedName;
            case CLAN_GUEST_MESSAGE:
                return "ClanGuest Msg" + cleanedName;
            case CLAN_GIM_CHAT:
                return "ClanGIM - " + cleanedName;
            case CLAN_GIM_MESSAGE:
                return "ClanGIM Msg" + cleanedName;
            case CLAN_GUEST_CHAT:
                return "ClanGuest - " + cleanedName;
            case CHALREQ_CLANCHAT:
                return "Chalreq Clan" + cleanedName;
            case PRIVATECHATOUT:
                return "Private Out - " + cleanedName;
            case FRIENDSCHAT:
                return "Friends Chat - " + cleanedName;
            case CHALREQ_FRIENDSCHAT:
                return "Chalreq Friends" + cleanedName;
            case FRIENDSCHATNOTIFICATION:
                return "FriendsChatNotify" + cleanedName;
            case BROADCAST:
                return "Broadcast" + cleanedName;
            case GAMEMESSAGE:
                return "Game Message" + cleanedName;
            case ENGINE:
                return "Engine" + cleanedName;
            case NPC_EXAMINE:
                return "NPC Examine" + cleanedName;
            case NPC_SAY:
                return "NPC Say" + cleanedName;
            case MESBOX:
                return "Mesbox" + cleanedName;
            case SPAM:
                return "Spam" + cleanedName;
            case DIALOG:
                return "Dialog" + cleanedName;
            case DIDYOUKNOW:
                return "DidYouKnow?" + cleanedName;
            case ITEM_EXAMINE:
                return "Item Examine" + cleanedName;
            case OBJECT_EXAMINE:
                return "Object Examine" + cleanedName;
            case WELCOME:
                return "Welcome" + cleanedName;
            case TRADE:
                return "Trade" + cleanedName;
            case TRADE_SENT:
                return "Trade Sent" + cleanedName;
            case TRADEREQ:
                return "Trade Req" + cleanedName;
            case CONSOLE:
                return "Console" + cleanedName;
            case MODAUTOTYPER:
                return "ModAutoTyper - " + cleanedName;
            case CHALREQ_TRADE:
                return "Chalreq Trade" + cleanedName;
            case IGNORENOTIFICATION:
                return "Ignore Notification" + cleanedName;
            case FRIENDNOTIFICATION:
                return "Friend Notification" + cleanedName;
            case UNKNOWN:
                return "Unknown" + cleanedName;
            default:
                return cleanedName;
        }
    }

    private String getCurrentTimestamp() {
        String customFormat = config.TimestampFormat();
        if (!customFormat.isEmpty()) {
              SimpleDateFormat dateFormat;
           try
           {
               dateFormat = new SimpleDateFormat(customFormat);
           }
           catch (IllegalArgumentException e) {
               dateFormat = new SimpleDateFormat("HH:mm");
            }
         return dateFormat.format(new Date());}
         return customFormat;
    }

    private String cleanString(String message)
    {
        return translateColourCodes(fillMessageVariables(message)).replaceAll("CA_ID:\\d+\\|", "").replace("<br>", "\n").replace("<lt>", "<").replace("<gt>", ">").replace('\u00A0', ' ').replace("<at>", "@");
    }

    /**
     * Some messages define values and refer to them with placeholders, which the game fills in:
     * <ul>
     * <li>{@code <str_quest_name_0=Fairytale I>Name has completed a quest: <str_quest_name_0>}</li>
     * <li>{@code Name received a drop: Bones<int_0=44> (<int_0:spacer> coins)} ({@code :spacer} adds thousands commas)</li>
     * </ul>
     * A name can be defined again later in the same message (drops of a stack define the amount, then the value),
     * so each placeholder uses the latest definition before it. Tags without an underscore (col, img, ...) are left alone.
     */
    private static final Pattern MESSAGE_VARIABLE = Pattern.compile("<([A-Za-z]+_[A-Za-z0-9_]+)(?:=([^>]*)|:([A-Za-z0-9_]+))?>");

    static String fillMessageVariables(String message)
    {
        if (message == null || message.indexOf('=') < 0)
        {
            return message;
        }
        // First definition of each name, for a placeholder that comes before its definition.
        Map<String, String> firstValues = new HashMap<>();
        Matcher matcher = MESSAGE_VARIABLE.matcher(message);
        while (matcher.find())
        {
            if (matcher.group(2) != null)
            {
                firstValues.putIfAbsent(matcher.group(1), matcher.group(2));
            }
        }
        if (firstValues.isEmpty())
        {
            return message;
        }

        Map<String, String> currentValues = new HashMap<>();
        matcher.reset();
        StringBuffer result = new StringBuffer();
        while (matcher.find())
        {
            String name = matcher.group(1);
            String replacement;
            if (matcher.group(2) != null)
            {
                currentValues.put(name, matcher.group(2));
                replacement = "";
            }
            else
            {
                String value = currentValues.getOrDefault(name, firstValues.get(name));
                replacement = value == null ? matcher.group() : formatMessageVariable(value, matcher.group(3));
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String formatMessageVariable(String value, String format)
    {
        if (format != null && format.startsWith("spacer"))
        {
            try
            {
                return String.format(Locale.ENGLISH, "%,d", Long.parseLong(value.trim()));
            }
            catch (NumberFormatException ignored)
            {
                // Not a whole number: show it as it is.
            }
        }
        return value;
    }

    /**
     * Colour codes the game swaps for colour tags, such as {@code @ach_comp@} in combat task messages.
     * These are the game's colours for a transparent chatbox, which suit Chat Panel's dark background.
     */
    private static final Map<String, String> COLOUR_CODES = new HashMap<>();
    static
    {
        String[][] codes = {
            {"clr_col", "</col>"}, {"clr", "</col>"}, {"clr_u", ""}, {"clr_str", ""}, {"clr_shad", ""},
            {"red", "ff0000"}, {"gre", "00ff00"}, {"blu", "0000ff"}, {"yel", "ffff00"}, {"cya", "00ffff"},
            {"mag", "ff00ff"}, {"whi", "ffffff"}, {"bla", "000000"}, {"dre", "800000"}, {"dbl", "000080"},
            {"dma", "800080"}, {"lre", "ff9040"}, {"or1", "ffb000"}, {"or2", "ff7000"}, {"or3", "ff3000"},
            {"or4", "ff981f"}, {"gr1", "c0ff00"}, {"gr2", "80ff00"}, {"gr3", "40ff00"},
            {"mes_hl_red", "ff3045"}, {"mes_hl_gre", "229628"}, {"mes_hl_pur", "a53fff"}, {"mes_hl_mag", "ff289d"},
            {"mes_hl_blu", "3366ff"}, {"mes_hl_cya", "00e6e6"}, {"mes_hl_ora", "ff8e32"},
            {"sail_txt", "0090bc"}, {"tblock_txt", "c356ef"},
            {"tempoross_warn", "ff9e7a"}, {"tempoross_info", "98ffff"}, {"tempoross_win", "ff9fff"}, {"tempoross_default", "ff9e7a"},
            {"sw_mes_red", "ff3232"}, {"sw_mes_blu", "3366ff"}, {"sw_mes_pur", "3366ff"},
            {"q_mes", "0ab0ff"}, {"ap_mes", "008cff"}, {"league_task_comp", "0cc919"}, {"xmas_mes", "0cc919"},
            {"ach_comp", "0cc919"}, {"hcm_wf", "a67c00"},
        };
        for (String[] code : codes)
        {
            COLOUR_CODES.put(code[0], code[1].startsWith("<") || code[1].isEmpty() ? code[1] : "<col=" + code[1] + ">");
        }
    }
    private static final Pattern COLOUR_CODE = Pattern.compile("@([a-z][a-z0-9_]*)@");

    /** Swaps game colour codes for colour tags. Codes this doesn't know are removed. Player chat writes @ as {@code <at>}, so it isn't affected. */
    static String translateColourCodes(String message)
    {
        if (message == null || message.indexOf('@') < 0)
        {
            return message;
        }
        Matcher matcher = COLOUR_CODE.matcher(message);
        StringBuffer result = new StringBuffer();
        while (matcher.find())
        {
            matcher.appendReplacement(result, Matcher.quoteReplacement(COLOUR_CODES.getOrDefault(matcher.group(1), "")));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String cleanDialogMessage(String message)
    {
        return message.replace("|", ": ");
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event) {
        if ("chatpanel".equals(event.getGroup()) && pluginManager.isPluginEnabled(this)) {
            SwingUtilities.invokeLater(() -> {
            if (event.getKey().startsWith("show")) {
                chatPanelSidebar.reloadPlugin();
            }
            if (event.getKey().equals("splitPMs")) {
                if (config.splitPMs()) {
                    chatPanelSidebar.splitIntoPMTabs();
                } else {
                    chatPanelSidebar.mergePMTabs();
                }
                chatPanelSidebar.reloadPlugin();
            }
            if (event.getKey().startsWith("Custom") && event.getKey().contains("tab")) {
                chatPanelSidebar.reloadPlugin();
            }
            if (event.getKey().startsWith("font") || event.getKey().endsWith("FontSize") || event.getKey().equals("tabFonts")) {
                chatPanelSidebar.updateFonts();
            }
            if (event.getKey().equals("fontFamily") && (config.fontFamily().equals(ChatPanelConfig.FontFamily.CUSTOM_FONT))) {
                chatPanelSidebar.fontLoadErrorShown = false;
                chatPanelSidebar.updateFonts();
                chatPanelSidebar.fontLoadErrorShown = true;
            }
            if (event.getKey().equals("AutoPop") && config.AutoPop() && !chatPanelSidebar.isPopout()) {
                chatPanelSidebar.togglePopout();
            }
            if (event.getKey().equals("hidePopoutIcon")) {
                if (!config.hidePopoutIcon() && chatPanelSidebar.isPopout()) {
                    chatPanelSidebar.popoutFrame.setIconImage(ImageUtil.loadImageResource(getClass(), "/ChatPanelimg.png"));
                } else if (config.hidePopoutIcon() && chatPanelSidebar.isPopout()) {
                    if (chatPanelSidebar.popoutFrame.isUndecorated()){
                        chatPanelSidebar.popoutFrame.setIconImage(null);
                    } else {
                        chatPanelSidebar.popoutFrame.setIconImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB));}
                    }
            }
            if (event.getKey().equals("DisablePopOut")) {
                chatPanelSidebar.refreshPopout();
            }
            if (event.getKey().equals("hideSidebarIcon")) {
                if (config.hideSidebarIcon() && navButton != null) {
                    clientToolbar.removeNavigation(navButton);
                } else {
                    navBuilder();
                }
            }
            if (event.getKey().equals("iconPosition") && !config.hideSidebarIcon() && navButton != null) {
                clientToolbar.removeNavigation(navButton);
                navBuilder();
            } else {
                chatPanelSidebar.updateChatStyles();
                if (chatPanelSidebar.isPopout()) {
                    chatPanelSidebar.setCactus(config.popoutOpacity());
                }
            }
            if (event.getKey().startsWith("hideSidebar")) {
                if (config.hideSidebarIcon()) {
                    String message = "<html>Hide Sidebar Icon enabled.<br> Turn plugin off/on with Auto-Pop Out Window enabled to spawn a Chat Panel.</html>";
                    JOptionPane.showMessageDialog(client.getCanvas(), message, "Notice", JOptionPane.WARNING_MESSAGE);
                }
            }
            if (config.hideSidebarIcon() && !config.AutoPop()) {
                String message = "<html>Warning: Hide Sidebar Icon is enabled but Auto-pop out window is not.<br>Enable Auto-pop out or disable Hide Sidebar Icon to access to Chat Panel.</html>";
                JOptionPane.showMessageDialog(client.getCanvas(), message, "Configuration Issue", JOptionPane.WARNING_MESSAGE);
            }});
        }
    }
}
