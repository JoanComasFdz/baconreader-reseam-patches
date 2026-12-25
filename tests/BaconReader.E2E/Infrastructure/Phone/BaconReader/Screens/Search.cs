// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using OpenQA.Selenium;
using OpenQA.Selenium.Appium.Android;

namespace BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;

/// <summary>
/// The search (SearchActivity), which "Search" in the main screen's toolbar opens: a field, "Search reddit", and what to
/// search the typed text for.
/// </summary>
public sealed class Search(AndroidDriver driver)
{
    private static readonly By Field = Locate.AppId("toolbarEdit");
    private static readonly By ForASubreddit = Locate.AppIdWithText("title", "FOR A SUBREDDIT /r/");

    /// <summary>Waits until the search shows its field.</summary>
    public Task WaitUntilShownAsync() =>
        Waiting.UntilShownAsync(driver, Field, TimeSpan.FromSeconds(10), "The search's \"Search reddit\"");

    /// <summary>Types <paramref name="text"/> in "Search reddit".</summary>
    public Task TypeAsync(string text) => OnScreen.ActAsync(driver, Field, field =>
    {
        field.Click();
        field.SendKeys(text);
    });

    /// <summary>Waits until the search offers what to search the typed text for.</summary>
    public Task WaitUntilOffersShownAsync() =>
        Waiting.UntilShownAsync(driver, ForASubreddit, TimeSpan.FromSeconds(10), "The search's \"FOR A SUBREDDIT /r/\"");

    /// <summary>Taps "FOR A SUBREDDIT /r/", which opens the sidebar of the subreddit with the typed name.</summary>
    public Task ClickForASubredditAsync() => OnScreen.PressAsync(driver, ForASubreddit);
}
