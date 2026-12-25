// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using JoanComasFdz.AssertingThat;

namespace BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;

/// <summary>What a test checks of where the sidebar's orange buttons are.</summary>
public static class SidebarButtonsLayoutSnapshotAssertions
{
    /// <summary>"OPEN SUBREDDIT" sits above "UNSUBSCRIBE" and "MESSAGE MODS", as wide as both and as tall as each.</summary>
    public static AssertingThat<SidebarButtonsLayoutSnapshot> ShowsOpenSubredditAboveUnsubscribeAndMessageMods(this AssertingThat<SidebarButtonsLayoutSnapshot> that)
    {
        var layout = that.InstanceToAssert;
        Assert.True(layout.OpenSubreddit is not null, "The sidebar shows no \"OPEN SUBREDDIT\", but one above \"UNSUBSCRIBE\" was expected.");
        var open = layout.OpenSubreddit.Value;
        Assert.True(
            open.Bottom <= layout.Unsubscribe.Top + 2 && open.Bottom <= layout.MessageMods.Top + 2,
            $"\"OPEN SUBREDDIT\" ends at {open.Bottom} px from the top, but above \"UNSUBSCRIBE\" and \"MESSAGE MODS\", which start at {layout.Unsubscribe.Top} and {layout.MessageMods.Top} px, was expected.");
        Assert.True(
            Math.Abs(open.Left - layout.Unsubscribe.Left) <= 2 && Math.Abs(open.Right - layout.MessageMods.Right) <= 2,
            $"\"OPEN SUBREDDIT\" goes from {open.Left} to {open.Right} px, but from the start of \"UNSUBSCRIBE\" to the end of \"MESSAGE MODS\", {layout.Unsubscribe.Left} to {layout.MessageMods.Right} px, was expected.");
        Assert.True(
            Math.Abs(open.Height - layout.Unsubscribe.Height) <= 2,
            $"\"OPEN SUBREDDIT\" is {open.Height} px tall, but as tall as \"UNSUBSCRIBE\", {layout.Unsubscribe.Height} px, was expected.");
        return that;
    }
}
