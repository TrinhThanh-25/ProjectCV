package com.example.demo.testdata.media;

import static com.example.demo.testdata.user.UserTestData.activeUser;

import com.example.demo.media.entity.MediaAsset;

public final class MediaTestData {

    private MediaTestData() {}

    public static MediaAsset ownedMediaAsset() {
        MediaAsset asset = new MediaAsset();
        asset.setId(23L);
        asset.setUser(activeUser());
        return asset;
    }
}
