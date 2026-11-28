package com.chatpanel;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MessageVariablesTest
{
	@Test
	public void fillsQuestBroadcastName()
	{
		assertEquals("Underclothes has completed a quest: Fairytale I - Growing Pains",
			ChatPanelPlugin.fillMessageVariables("<str_quest_name_0=Fairytale I - Growing Pains>Underclothes has completed a quest: <str_quest_name_0>"));
	}

	@Test
	public void fillsSeveralVariables()
	{
		assertEquals("A got 5 B",
			ChatPanelPlugin.fillMessageVariables("<str_a_0=A><int_n_0=5><str_b_0=B><str_a_0> got <int_n_0> <str_b_0>"));
	}

	@Test
	public void leavesNormalTagsAlone()
	{
		String message = "<col=ff0000>Red</col> <img=3> text";
		assertEquals(message, ChatPanelPlugin.fillMessageVariables(message));
	}

	@Test
	public void leavesPlainTextAlone()
	{
		assertEquals("2 + 2 = 4", ChatPanelPlugin.fillMessageVariables("2 + 2 = 4"));
	}
}
