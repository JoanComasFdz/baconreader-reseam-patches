// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.onelouder.baconreader.reddit;

import java.util.List;

public class Listing extends Thing {
    public static class ListingData extends ThingData {
        public String after;
        public List<Thing> children;
    }

    public <T> List<T> getChildren(Class<T> cls) {
        return null;
    }
}
