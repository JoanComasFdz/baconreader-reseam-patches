// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using JoanComasFdz.AssertingThat;

namespace BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;

/// <summary>What a test checks of the sidebar.</summary>
public static class SidebarSnapshotAssertions
{
    /// <summary>The sidebar is the one of <paramref name="subreddit"/>.</summary>
    public static AssertingThat<SidebarSnapshot> ShowsTheSubreddit(this AssertingThat<SidebarSnapshot> that, string subreddit)
    {
        var shown = that.InstanceToAssert.Subreddit;
        Assert.True(shown == subreddit, $"The sidebar shows \"{shown}\", but \"{subreddit}\" was expected.");
        return that;
    }
}
