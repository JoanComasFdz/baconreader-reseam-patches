// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using System.Drawing;
using OpenQA.Selenium;
using OpenQA.Selenium.Appium.Android;

namespace BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;

/// <summary>
/// A subreddit's sidebar (SidebarActivity), which "View Sidebar" and a search for a subreddit open: a field with its
/// name, which searches for another one, its subscribe buttons, under the "OPEN SUBREDDIT" of "Open subreddit from
/// sidebar", then "MODERATORS" and "MULTIREDDITS", and the row "Subreddit wikis" adds under them, "WIKI", once the
/// subreddit has loaded.
/// </summary>
public sealed class Sidebar(AndroidDriver driver)
{
    private static readonly By Moderators = Locate.AppId("moderators");
    private static readonly By SearchField = Locate.AppId("searchView");
    private static readonly By Unsubscribe = Locate.ButtonWithText("UNSUBSCRIBE");
    private static readonly By MessageMods = Locate.ButtonWithText("MESSAGE MODS");
    // A button the patch makes in code, above "UNSUBSCRIBE", found by its text.
    private static readonly By OpenSubreddit = Locate.ButtonWithText("OPEN SUBREDDIT");
    // A button the patch makes in code, under "MODERATORS", found by its text.
    private static readonly By Wiki = Locate.ButtonWithText("WIKI");

    /// <summary>Waits until the sidebar shows its subreddit: "MODERATORS" shows once it has loaded.</summary>
    public Task WaitUntilShownAsync() =>
        Waiting.UntilShownAsync(driver, Moderators, TimeSpan.FromSeconds(15), "The sidebar's \"MODERATORS\"");

    /// <summary>Types <paramref name="subreddit"/> in the search field, over the name it shows.</summary>
    public Task TypeInSearchFieldAsync(string subreddit) => OnScreen.ActAsync(driver, SearchField, field =>
    {
        field.Click();
        field.Clear();
        field.SendKeys(subreddit);
    });

    /// <summary>Taps the keyboard's Done, which loads the sidebar of the subreddit typed in the search field.</summary>
    public Task ClickKeyboardDoneAsync() => OnScreen.DoAsync(driver, () =>
        driver.ExecuteScript("mobile: performEditorAction", new Dictionary<string, object> { ["action"] = "done" }));

    /// <summary>Taps "OPEN SUBREDDIT", which opens the subreddit's posts.</summary>
    public Task ClickOpenSubredditAsync() => OnScreen.PressAsync(driver, OpenSubreddit);

    /// <summary>The subreddit the sidebar shows.</summary>
    public Task<SidebarSnapshot> ReadAsync() =>
        OnScreen.ReadAsync(driver, () => new SidebarSnapshot(driver.FindElement(SearchField).Text));

    /// <summary>Where "OPEN SUBREDDIT", "UNSUBSCRIBE" and "MESSAGE MODS" are on the screen; null for "OPEN SUBREDDIT" when it doesn't show.</summary>
    public Task<SidebarButtonsLayoutSnapshot> ReadButtonsLayoutAsync() =>
        OnScreen.ReadAsync(driver, () => new SidebarButtonsLayoutSnapshot(
            driver.FindElements(OpenSubreddit).Where(open => open.Displayed).Select(Bounds).Cast<Rectangle?>().FirstOrDefault(),
            Bounds(driver.FindElement(Unsubscribe)),
            Bounds(driver.FindElement(MessageMods))));

    /// <summary>Taps "WIKI", which opens the subreddit's wiki in BaconReader's browser.</summary>
    public Task ClickWikiAsync() => OnScreen.PressAsync(driver, Wiki);

    /// <summary>Where "MODERATORS" and "WIKI" are on the screen; null for "WIKI" when it doesn't show.</summary>
    public Task<SidebarLayoutSnapshot> ReadLayoutAsync() =>
        OnScreen.ReadAsync(driver, () => new SidebarLayoutSnapshot(
            Bounds(driver.FindElement(Moderators)),
            driver.FindElements(Wiki).Where(wiki => wiki.Displayed).Select(Bounds).Cast<Rectangle?>().FirstOrDefault()));

    private static Rectangle Bounds(IWebElement element) => new(element.Location, element.Size);
}

/// <summary>Where the sidebar's "MODERATORS" and "WIKI" are on the screen, in pixels; null for "WIKI" when it doesn't show.</summary>
public sealed record SidebarLayoutSnapshot(Rectangle Moderators, Rectangle? Wiki);

/// <summary>The name of the subreddit the sidebar shows, in its search field.</summary>
public sealed record SidebarSnapshot(string Subreddit);

/// <summary>Where the sidebar's "OPEN SUBREDDIT", "UNSUBSCRIBE" and "MESSAGE MODS" are on the screen, in pixels; null for "OPEN SUBREDDIT" when it doesn't show.</summary>
public sealed record SidebarButtonsLayoutSnapshot(Rectangle? OpenSubreddit, Rectangle Unsubscribe, Rectangle MessageMods);
