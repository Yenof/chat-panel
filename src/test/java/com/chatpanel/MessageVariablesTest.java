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

	@Test
	public void fillsDropValueWithCommas()
	{
		assertEquals("Squiddle received a drop: Elder venator fang (747,290 coins) from Maggot King.",
			ChatPanelPlugin.fillMessageVariables("Squiddle received a drop: Elder venator fang<int_0=747290> (<int_0:spacer> coins) from Maggot King."));
	}

	@Test
	public void usesLatestDefinitionWhenANameIsRedefined()
	{
		assertEquals("Sir Jaquez received a drop: 5 x Oathplate shards (747,290 coins) from Yama.",
			ChatPanelPlugin.fillMessageVariables("Sir Jaquez received a drop: <int_0=5><int_0:spacer> x Oathplate shards<int_0=747290> (<int_0:spacer> coins) from Yama."));
	}

	@Test
	public void fillsPlaceholderDefinedLater()
	{
		assertEquals("Nefarious has reached 17,000,000 XP in Sailing.",
			ChatPanelPlugin.fillMessageVariables("Nefarious has reached <int_0:spacer> XP in Sailing.<int_0=17000000>"));
	}

	@Test
	public void colourCodesBecomeColourTags()
	{
		assertEquals("You have failed <col=0cc919>Perfect Nylocas</col>: Tongs hit a Nylocas Hagios with the wrong style.",
			ChatPanelPlugin.translateColourCodes("You have failed @ach_comp@Perfect Nylocas</col>: Tongs hit a Nylocas Hagios with the wrong style."));
	}

	@Test
	public void unknownColourCodesAreRemovedAndOtherTextKept()
	{
		assertEquals("New text and a@b.com", ChatPanelPlugin.translateColourCodes("@some_new_code@New text and a@b.com"));
	}
}
