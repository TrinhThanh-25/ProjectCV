package com.trinhthanh.marketplace.media.internal.entity.enums;

/** Where an Image is in its life. A rejected or stale PENDING Image is deleted, so there is no other state. */
public enum ImageStatus {
    /** A slot was issued and the picture is not confirmed yet. */
    PENDING,
    /** The picture was checked and its sizes are stored. */
    CONFIRMED
}
