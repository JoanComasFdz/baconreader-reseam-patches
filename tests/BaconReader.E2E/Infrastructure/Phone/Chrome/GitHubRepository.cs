// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using System.Drawing;
using OpenQA.Selenium.Appium.Android;
using OpenQA.Selenium.Interactions;

namespace BaconReader.E2E.Infrastructure.Phone.Chrome;

/// <summary>
/// A repository's page on GitHub, in Chrome: its files, then its README, whose first link adds the repository to the
/// patcher's manager. The page is read through Chrome's DevTools (<see cref="ChromeDevTools"/>): UiAutomator sees only an
/// empty "Web View" since Chrome 158. Swipes and taps still land on the screen, where the page shows.
/// </summary>
public sealed class GitHubRepository(AndroidDriver driver)
{
    // The page's list of files, whose heading ("Folders and files", for screen readers) is there once it loaded; the
    // README comes below it.
    private const string FilesShown = "document.body.textContent.includes('Folders and files')";

    // Where the README's "➕ Add to Reseam Manager" is in the page, in CSS pixels from the page's top left corner on the
    // screen, and how many screen pixels a CSS pixel takes.
    private const string AddToReseamManager = """
        (() => {
          const link = [...document.querySelectorAll('a')].find(a => a.textContent.includes('Add to Reseam Manager'));
          if (!link) return null;
          const r = link.getBoundingClientRect();
          return { X: r.x + r.width / 2, Y: r.y + r.height / 2, Ratio: devicePixelRatio };
        })()
        """;

    // Chrome's toolbar, above the page while it shows: it slides away once the page scrolls down.
    private static readonly OpenQA.Selenium.By Toolbar = Locate.ChromeId("toolbar");

    // Where Chrome draws the page, the toolbar's place included.
    private static readonly OpenQA.Selenium.By PageArea = Locate.ChromeId("compositor_view_holder");

    /// <summary>Waits until the page shows the repository's files.</summary>
    public Task WaitUntilShownAsync() =>
        Waiting.UntilAsync(
            () => ChromeDevTools.EvaluateInShownPage<bool>(FilesShown),
            TimeSpan.FromSeconds(30),
            "The repository's page on GitHub");

    /// <summary>
    /// Taps the README's "➕ Add to Reseam Manager", swiping the page up to it, as a finger does: the link opens Reseam
    /// Manager. Chrome's page answers
    /// UiAutomator's scroll gesture as if it couldn't scroll further each time (2026-11-10), so it is swiped.
    /// </summary>
    public async Task ClickAddToReseamManagerAsync()
    {
        for (var swipes = 0; LinkOnTheScreen() is null; swipes++)
        {
            if (swipes == 15)
            {
                throw new InvalidOperationException("The README's \"➕ Add to Reseam Manager\" wasn't on the screen after 15 swipes.");
            }

            await OnScreen.DoAsync(driver, SwipeUp);
        }

        await OnScreen.PressAtAsync(driver, () => LinkOnTheScreen() ?? throw new InvalidOperationException("The README's \"➕ Add to Reseam Manager\" left the screen."));
    }

    // Where the link is on the screen, when it is above the screen's bottom quarter, where a tap lands on it; else null.
    private Point? LinkOnTheScreen()
    {
        if (ChromeDevTools.EvaluateInShownPage<LinkInPage>(AddToReseamManager) is not { } link)
        {
            return null;
        }

        var height = driver.Manage().Window.Size.Height;
        var top = PageTop();
        var at = new Point((int)Math.Round(link.X * link.Ratio), top + (int)Math.Round(link.Y * link.Ratio));
        return at.Y > top && at.Y < height * 3 / 4 ? at : null;
    }

    // Where the page's top is on the screen: under Chrome's toolbar while it shows, else at the top of where Chrome draws.
    private int PageTop()
    {
        var toolbar = driver.FindElements(Toolbar).FirstOrDefault(shown => shown.Displayed);
        return toolbar is not null
            ? toolbar.Location.Y + toolbar.Size.Height
            : driver.FindElement(PageArea).Location.Y;
    }

    // The link's center in the page, in CSS pixels, and the screen pixels a CSS pixel takes.
    private sealed record LinkInPage(double X, double Y, double Ratio);

    // A swipe up the middle of the screen, from 3/4 of its height to 1/3: the page moves up by about half a screen.
    private void SwipeUp()
    {
        var size = driver.Manage().Window.Size;
        var from = new Point(size.Width / 2, size.Height * 3 / 4);
        var to = new Point(size.Width / 2, size.Height / 3);
        var finger = new PointerInputDevice(PointerKind.Touch, "finger");
        var swipe = new ActionSequence(finger, 0);
        swipe.AddAction(finger.CreatePointerMove(CoordinateOrigin.Viewport, from.X, from.Y, TimeSpan.Zero));
        swipe.AddAction(finger.CreatePointerDown(MouseButton.Touch));
        swipe.AddAction(finger.CreatePointerMove(CoordinateOrigin.Viewport, to.X, to.Y, TimeSpan.FromMilliseconds(500)));
        swipe.AddAction(finger.CreatePointerUp(MouseButton.Touch));
        OnScreen.PerformSwipe(driver, swipe, from, to);
    }
}
