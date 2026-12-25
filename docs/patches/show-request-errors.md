<!-- SPDX-FileCopyrightText: 2026 JoanComasFdz -->
<!-- SPDX-License-Identifier: GPL-3.0-only -->
<!-- scenarios: ShowRequestErrorsTests, ShowRequestErrorsLoggedOutTests -->

# Show request errors

A failed Reddit request shows its real error, and a subreddit Reddit hides from you says why, instead of BaconReader's message that it stopped working in July 2023 or that the subreddit is private.

- The error says what went wrong, such as "reddit: 500 Internal Server Error", or Reddit's own explanation when it sends
  one, such as "reddit: You need to be a moderator to do that".
- Logged out, feeds, subreddits and sidebars say "You're not logged in. Reddit shows its subreddits in apps only to
  users who are logged in.", and how to log in.
- An NSFW subreddit Reddit doesn't show you says "This subreddit is NSFW. Reddit shows NSFW subreddits in apps only to
  users who moderate one.", and that you can create one of your own to see it, instead of showing only Reddit's post
  "Go to Reddit to view mature content".
- "This subreddit is private" stays for the subreddits Reddit refuses to show while you're logged in.
- When the connection drops, the error is "The target server failed to respond".
- BaconReader's Reddit requests have no timeout: a slow answer keeps the feed loading.

No settings.

**Limits**:
- Logged out, an NSFW subreddit shows the login message: Reddit says which subreddits are NSFW only once you log in.
