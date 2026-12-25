// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

using BaconReader.E2E.Infrastructure;
using BaconReader.E2E.Infrastructure.Phone.BaconReader.Screens;
using BaconReader.E2E.Infrastructure.Vocabulary;
using JoanComasFdz.AssertingThat;

namespace BaconReader.E2E.Scenarios.Startup.Misc;

/// <summary>
/// "Show request errors" before logging in: Reddit refuses every feed, and the feed says to log in. Its other scenario,
/// <c>ShowRequestErrorsTests</c>, plays logged in, which a LoggedIn scenario's app always is.
/// </summary>
public sealed class ShowRequestErrorsLoggedOutTests : BaseE2E
{
    [Theory, PlayOnPhone]
    [PatchedWith(Patch.SpoofClient, Patch.ShowRequestErrors)]
    [TestDescription("""
        @phone
        Scenario: Show request errors asks a logged-out user to log in
          Given Reddit has a post "Hello from r/e2e" in r/e2e
          And BaconReader is patched with "Spoof client"
          And BaconReader is patched with "Show request errors"
          And BaconReader is installed
          When I open BaconReader
          And I tap "GOT IT :(" on "FINAL RELEASE ANNOUNCEMENT!"
          Then the feed shows the error "You're not logged in. Reddit shows its subreddits in apps only to users who are logged in. To log in, open the left menu and tap "Add account"."
        """)]
    public async Task ShowRequestErrorsAsksALoggedOutUserToLogIn(Screen screen)
    {
        // Given
        Reddit.HasAPost("Hello from r/e2e", "e2e");

        // When
        await Phone.Launcher.OpenBaconReaderAsync();
        await Phone.BaconReader.FinalReleaseAnnouncement.WaitUntilShownAsync();
        await Phone.BaconReader.FinalReleaseAnnouncement.ClickGotItAsync();
        await Phone.BaconReader.Main.WaitUntilShownAsync();
        await Phone.BaconReader.Main.Posts.WaitUntilMessageShownAsync();

        // Then
        var loggedOut = await Phone.BaconReader.Main.Posts.ReadAsync();
        Asserting.That(loggedOut).ShowsTheError("You're not logged in. Reddit shows its subreddits in apps only to users who are logged in. To log in, open the left menu and tap \"Add account\".");
    }
}
