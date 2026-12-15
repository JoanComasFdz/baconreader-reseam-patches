// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.onelouder.baconreader.reddit;

public class Link {
    public String domain;
    public Media media;
    public String permalink;
    public RedditPreview preview;
    public String title;
    public String url;

    public boolean isRedditVideo() {
        return false;
    }
}
