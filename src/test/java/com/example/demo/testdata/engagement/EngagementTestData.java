package com.example.demo.testdata.engagement;

import static com.example.demo.testdata.catalog.ProductTestData.activeProduct;
import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.order.OrderTestData.reviewableOrderItem;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.user.UserTestData.activeUser;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.order.entity.OrderItem;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

public final class EngagementTestData {

    private EngagementTestData() {}

    public static Review review() {
        OrderItem item = reviewableOrderItem();
        Review review = Review.builder()
            .id(15L)
            .rating(4)
            .comment("Good")
            .createdAt(EVENT_TIME.plus(3, ChronoUnit.DAYS))
            .orderItem(item)
            .user(item.getOrder().getCheckout().getUser())
            .images(new ArrayList<>())
            .build();
        item.setReview(review);
        return review;
    }

    public static ReviewRequest reviewRequest() {
        ReviewRequest request = new ReviewRequest();
        request.setRating(4);
        request.setComment("Good");
        request.setImageIds(new ArrayList<>());
        return request;
    }

    public static UserShopFollow shopFollow() {
        UserShopFollow follow = new UserShopFollow();
        follow.setId(16L);
        follow.setUser(activeUser());
        follow.setShop(activeShop());
        follow.setFollowedAt(EVENT_TIME);
        return follow;
    }

    public static Wishlist wishlistItem() {
        Wishlist item = new Wishlist();
        item.setId(17L);
        item.setUser(activeUser());
        item.setProduct(activeProduct());
        item.setAddedAt(EVENT_TIME);
        return item;
    }
}
