package com.example.demo.order.converter;

import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.media.ImageUploadTestData.image;
import static com.example.demo.testdata.order.OrderTestData.order;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.engagement.entity.Review;
import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.entity.OrderItem;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderItemConverterTest {

    private final OrderItemConverter converter = new OrderItemConverter();

    @Test
    void toResponse_shouldOmitAssociationIds_whenAssociationsAreMissing() {
        OrderItemResponse result = converter.toResponse(new OrderItem());

        assertThat(result.getProductId()).isNull();
        assertThat(result.getProductVariantId()).isNull();
        assertThat(result.getOrderId()).isNull();
        assertThat(result.getReviewId()).isNull();
    }

    @Test
    void toResponse_shouldKeepVariantIdAndSnapshots_whenProductIsMissing() {
        OrderItem item = item();
        item.getProductVariant().setProduct(null);

        OrderItemResponse result = converter.toResponse(item);

        assertThat(result.getProductVariantId()).isEqualTo(4L);
        assertThat(result.getProductId()).isNull();
        assertThat(result.getProductNameSnapshot()).isEqualTo("Historical name");
        assertThat(result.getImageIdSnapshot()).isEqualTo(20L);
    }

    @Test
    void toResponseList_shouldMapSnapshotsInInputOrder() {
        OrderItem first = item();
        OrderItem second = item();
        second.setId(2L);
        second.setProductNameSnapshot("Second historical name");
        OrderItemResponse secondExpected = expected();
        secondExpected.setId(2L);
        secondExpected.setProductNameSnapshot("Second historical name");

        List<OrderItemResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(List.of(expected(), secondExpected));
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    private OrderItem item() {
        Review review = new Review();
        review.setId(11L);
        return OrderItem.builder()
            .id(9L)
            .order(order())
            .productVariant(variant())
            .review(review)
            .productNameSnapshot("Historical name")
            .variantOptionsSnapshot("Old option")
            .imageSnapshot(image(20L))
            .unitPriceSnapshot(new BigDecimal("10"))
            .quantity(2)
            .lineTotal(new BigDecimal("20"))
            .build();
    }

    private OrderItemResponse expected() {
        return OrderItemResponse.builder()
            .id(9L)
            .orderId(6L)
            .productId(3L)
            .productVariantId(4L)
            .reviewId(11L)
            .productNameSnapshot("Historical name")
            .variantOptionsSnapshot("Old option")
            .imageIdSnapshot(20L)
            .unitPriceSnapshot(new BigDecimal("10"))
            .quantity(2)
            .lineTotal(new BigDecimal("20"))
            .build();
    }
}
