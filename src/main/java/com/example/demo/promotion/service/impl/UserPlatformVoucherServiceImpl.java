package com.example.demo.promotion.service.impl;

import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.promotion.validator.UserPlatformVoucherValidator;
import com.example.demo.user.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserPlatformVoucherServiceImpl implements UserPlatformVoucherService {

    @PersistenceContext
    private EntityManager entityManager;

    private final UserPlatformVoucherRepository repository;
    private final UserPlatformVoucherConverter converter;
    private final UserService userService;
    private final PlatformVoucherService platformVoucherService;
    private final UserPlatformVoucherValidator userPlatformVoucherValidator;

    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;

    @Override
    @Transactional(readOnly = true)
    public com.example.demo.common.response.PageResponse<
                    com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>
            getFilteredVouchers(
                    Long userId,
                    Long shopId,
                    Pageable pageable,
                    com.example.demo.promotion.dto.request.VoucherFilter filter) {
        userService.getUserEntity(userId);
        var page=voucherQueries.page(filter,pageable,userId,shopId,true);
        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
        var counts=platformVoucherService.getRedemptionCounts(ids);
        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>();
        var entities =
                repository.findByUserIdAndPlatformVoucherIdIn(userId, ids).stream()
                        .collect(
                                java.util.stream.Collectors.toMap(
                                        e -> e.getPlatformVoucher().getId(), e -> e));
        for (var row : page) {
            var entity = entities.get(row.id());
            var response = converter.toSummaryResponse(entity, counts.getOrDefault(row.id(), 0L));
            if (row.savings() != null) {
                response.setAvailable(true);
                response.setCartEvaluation(
                        new com.example.demo.promotion.dto.response.CartEvaluationResponse(
                                true, row.savings(), "VND"));
            }
            result.add(response);
        }
        return PageConverter.toResponse(page,result);
    }

    @Override
    @Transactional
    public UserPlatformVoucher getUserPlatformVoucherEntityForUpdate(Long userId, Long voucherId) {
        UserPlatformVoucher allocation = repository
            .findForUpdateByUserIdAndPlatformVoucherId(userId, voucherId)
            .orElseThrow(() -> new ResourceNotFoundException("User platform voucher not found"));
        entityManager.refresh(allocation);
        userPlatformVoucherValidator.validateUserPlatformVoucher(allocation);
        return allocation;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId, Pageable pageable) {
        userService.getUserEntity(userId);
        Instant now = Instant.now();
        Page<UserPlatformVoucher> allocations = repository.findRetrievableByUserId(userId, now, pageable);
        Map<Long, Long> counts = platformVoucherService.getRedemptionCounts(
            allocations
                .stream()
                .map(allocation -> allocation.getPlatformVoucher().getId())
                .distinct()
                .toList()
        );
        return PageConverter.toResponse(allocations, converter.toSummaryResponseList(allocations.getContent(), counts));
    }

    @Override
    @Transactional(readOnly = true)
    public UserPlatformVoucher getUserPlatformVoucherEntity(Long userId, Long voucherId) {
        Instant now = Instant.now();
        UserPlatformVoucher allocation = repository
            .findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(userId, voucherId, 0)
            .filter(candidate ->
                VoucherUtils.isNotExpired(candidate.getPlatformVoucher().getValidUntil(), now)
            )
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "User platform voucher not found for user ID: " +
                        userId +
                        " and voucher ID: " +
                        voucherId
                )
            );
        return allocation;
    }

    @Override
    @Transactional
    public void consumeUserPlatformVoucher(UserPlatformVoucher allocation) {
        if (allocation == null) {
            userPlatformVoucherValidator.validateUserPlatformVoucher(null);
        }
        allocation = getUserPlatformVoucherEntityForUpdate(
            allocation.getUser().getId(),
            allocation.getPlatformVoucher().getId()
        );
        allocation.setQuantity(allocation.getQuantity() - 1);
        repository.saveAndFlush(allocation);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserPlatformVoucher> getUserPlatformVoucherAllocationEntity(
        Long userId,
        Long voucherId
    ) {
        return repository.findByUserIdAndPlatformVoucherId(userId, voucherId);
    }
}
