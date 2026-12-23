package com.trinhthanh.marketplace.shared.text;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;

/** Builds a slug from a name (Shop and Product slugs). Pure logic. */
public final class Slugs {

    public static final int MAX_LENGTH = 100;

    private Slugs() {}

    /** The readable ASCII form of {@code name}, at most {@value #MAX_LENGTH} characters; {@code fallback} when nothing is left. */
    public static String base(String name, String fallback) {
        String folded = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd');
        String slug = folded.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > MAX_LENGTH) {
            String cut = slug.substring(0, MAX_LENGTH);
            int boundary = cut.lastIndexOf('-');
            // Cut at a '-' boundary where possible: when the next character is already '-', the cut is clean.
            slug = slug.charAt(MAX_LENGTH) == '-' || boundary <= 0 ? cut : cut.substring(0, boundary);
            slug = slug.replaceAll("-+$", "");
        }
        return slug.isEmpty() ? fallback : slug;
    }

    /** {@code base} if it is free, else {@code base-2}, {@code base-3} and so on: the lowest free one. */
    public static String lowestFree(String base, Collection<String> taken) {
        if (!taken.contains(base)) {
            return base;
        }
        int suffix = 2;
        while (taken.contains(base + "-" + suffix)) {
            suffix++;
        }
        return base + "-" + suffix;
    }
}
