// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using BaconReader.E2E.Infrastructure;
using BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;
using BaconReader.E2E.Infrastructure.Vocabulary;
using JoanComasFdz.AssertingThat;

namespace BaconReader.E2E.Scenarios.LoggedIn.Posts;

/// <summary>
/// "Open subreddit from sidebar": "OPEN SUBREDDIT" in a subreddit's sidebar, which a search for a subreddit shows, opens
/// its posts, and Back returns to the sidebar.
/// </summary>
public sealed class OpenSubredditFromSidebarTests : BaseE2E
{
    [Theory, PlayOnPhone]
    [PatchedWithEveryPatch]
    [TestDescription("""
        @phone
        Scenario: Open subreddit from sidebar opens the posts of a subreddit I searched for
          Given Reddit has a post "Crispy bacon" in r/bacon
          And Reddit has a post "Hello from r/e2e" in r/e2e
          And BaconReader is patched with every patch
          And the test account is logged in
          And BaconReader is open
          When I tap "Search" in the toolbar
          And I type "bacon" in "Search reddit"
          And I tap "FOR A SUBREDDIT /r/"
          Then the sidebar shows "bacon"
          And "OPEN SUBREDDIT" sits above "UNSUBSCRIBE" and "MESSAGE MODS"
          When I tap "OPEN SUBREDDIT"
          Then the toolbar shows the "bacon" feed
          And the feed shows the post "Crispy bacon"
          When I tap Back
          Then the sidebar shows "bacon"
          # Another subreddit, searched for in the sidebar itself.
          When I type "e2e" in the sidebar's search field
          And I tap the keyboard's Done
          Then the sidebar shows "e2e"
          When I tap "OPEN SUBREDDIT"
          Then the toolbar shows the "e2e" feed
          And the feed shows the post "Hello from r/e2e"
        """)]
    public async Task OpenSubredditFromSidebarOpensThePostsOfASubredditISearchedFor(Screen screen)
    {
        // Given
        Reddit.HasAPost("Crispy bacon", "bacon");
        Reddit.HasAPost("Hello from r/e2e", "e2e");
        Reddit.TheTestAccountIsLoggedIn();
        await Phone.BaconReader.OpenAsync();

        // When
        await Phone.BaconReader.Main.Toolbar.ClickSearchAsync();
        await Phone.BaconReader.Search.WaitUntilShownAsync();
        await Phone.BaconReader.Search.TypeAsync("bacon");
        await Phone.BaconReader.Search.WaitUntilOffersShownAsync();
        await Phone.BaconReader.Search.ClickForASubredditAsync();
        await Phone.BaconReader.Sidebar.WaitUntilShownAsync();

        // Then
        var searched = await Phone.BaconReader.Sidebar.ReadAsync();
        var buttons = await Phone.BaconReader.Sidebar.ReadButtonsLayoutAsync();
        Asserting.That(searched).ShowsTheSubreddit("bacon");
        Asserting.That(buttons).ShowsOpenSubredditAboveUnsubscribeAndMessageMods();

        // When
        await Phone.BaconReader.Sidebar.ClickOpenSubredditAsync();
        await Phone.BaconReader.Main.Toolbar.WaitUntilFeedShownAsync(new Feed.Subreddit("bacon"));
        await Phone.BaconReader.Main.Posts.WaitUntilPostShownAsync("Crispy bacon");

        // Then
        var baconToolbar = await Phone.BaconReader.Main.Toolbar.ReadAsync();
        var baconPosts = await Phone.BaconReader.Main.Posts.ReadAsync();
        Asserting.That(baconToolbar).ShowsFeed(new Feed.Subreddit("bacon"));
        Asserting.That(baconPosts).ShowsThePosts("Crispy bacon");

        // When
        await Phone.GoBackAsync();
        await Phone.BaconReader.Sidebar.WaitUntilShownAsync();

        // Then
        var backInTheSidebar = await Phone.BaconReader.Sidebar.ReadAsync();
        Asserting.That(backInTheSidebar).ShowsTheSubreddit("bacon");

        // When
        // Another subreddit, searched for in the sidebar itself.
        await Phone.BaconReader.Sidebar.TypeInSearchFieldAsync("e2e");
        await Phone.BaconReader.Sidebar.ClickKeyboardDoneAsync();
        await Phone.BaconReader.Sidebar.WaitUntilShownAsync();

        // Then
        var another = await Phone.BaconReader.Sidebar.ReadAsync();
        Asserting.That(another).ShowsTheSubreddit("e2e");

        // When
        await Phone.BaconReader.Sidebar.ClickOpenSubredditAsync();
        await Phone.BaconReader.Main.Toolbar.WaitUntilFeedShownAsync(new Feed.Subreddit("e2e"));
        await Phone.BaconReader.Main.Posts.WaitUntilPostShownAsync("Hello from r/e2e");

        // Then
        var e2eToolbar = await Phone.BaconReader.Main.Toolbar.ReadAsync();
        var e2ePosts = await Phone.BaconReader.Main.Posts.ReadAsync();
        Asserting.That(e2eToolbar).ShowsFeed(new Feed.Subreddit("e2e"));
        Asserting.That(e2ePosts).ShowsThePosts("Hello from r/e2e");
    }
}
