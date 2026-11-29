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
import java.util.List;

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
        return reviewRequest(4, "Good", new ArrayList<>());
    }

    public static ReviewRequest reviewRequest(Integer rating, String comment, List<Long> imageIds) {
        ReviewRequest request = new ReviewRequest();
        request.setRating(rating);
        request.setComment(comment);
        request.setImageIds(imageIds == null ? null : new ArrayList<>(imageIds));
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
