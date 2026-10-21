package com.example.demo.promotion.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.promotion.validator.UserPlatformVoucherValidator;
import com.example.demo.user.service.UserService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserPlatformVoucherServiceImpl implements UserPlatformVoucherService {

    private final UserPlatformVoucherRepository repository;
    private final UserPlatformVoucherConverter converter;
    private final UserService userService;
    private final PlatformVoucherService platformVoucherService;
    private final UserPlatformVoucherValidator userPlatformVoucherValidator;

    @Override
    @Transactional(readOnly = true)
    public List<PlatformVoucherSummaryResponse> getPlatformVouchers(Long userId) {
        userService.getUserEntity(userId);
        LocalDateTime now = LocalDateTime.now();
        List<UserPlatformVoucher> allocations = repository
            .findByUserIdAndQuantityGreaterThan(userId, 0)
            .stream()
            .filter(allocation ->
                VoucherUtils.isNotExpired(allocation.getPlatformVoucher().getValidUntil(), now)
            )
            .toList();
        Map<Long, Long> counts = platformVoucherService.getRedemptionCounts(
            allocations
                .stream()
                .map(allocation -> allocation.getPlatformVoucher().getId())
                .distinct()
                .toList()
        );
        return converter.toSummaryResponseList(allocations, counts);
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformVoucherDetailResponse getPlatformVoucher(Long userId, Long voucherId) {
        UserPlatformVoucher allocation = getUserPlatformVoucherEntity(userId, voucherId);
        long count = platformVoucherService
            .getRedemptionCounts(List.of(voucherId))
            .getOrDefault(voucherId, 0L);
        return converter.toDetailResponse(allocation, count);
    }

    @Override
    @Transactional(readOnly = true)
    public UserPlatformVoucher getUserPlatformVoucherEntity(Long userId, Long voucherId) {
        LocalDateTime now = LocalDateTime.now();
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
        userPlatformVoucherValidator.validateUserPlatformVoucher(allocation);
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
