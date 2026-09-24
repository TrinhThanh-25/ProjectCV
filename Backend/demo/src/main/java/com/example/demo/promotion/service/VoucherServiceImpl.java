package com.example.demo.promotion.service;

import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.converter.PlatformVoucherRedemptionConverter;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.converter.ShopVoucherRedemptionConverter;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.request.ShopVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherResponse;
import com.example.demo.promotion.dto.response.ShopVoucherResponse;
import com.example.demo.promotion.dto.response.ShopVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.UserPlatformVoucherResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRedemptionRepository;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.promotion.repository.ShopVoucherRedemptionRepository;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoucherServiceImpl implements VoucherService {
    private final PlatformVoucherRepository platformVoucherRepository;
    private final PlatformVoucherRedemptionRepository platformVoucherRedemptionRepository;
    private final ShopVoucherRepository shopVoucherRepository;
    private final ShopVoucherRedemptionRepository shopVoucherRedemptionRepository;
    private final UserPlatformVoucherRepository userPlatformVoucherRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final PlatformVoucherConverter platformVoucherConverter;
    private final PlatformVoucherRedemptionConverter platformVoucherRedemptionConverter;
    private final ShopVoucherConverter shopVoucherConverter;
    private final ShopVoucherRedemptionConverter shopVoucherRedemptionConverter;
    private final UserPlatformVoucherConverter userPlatformVoucherConverter;

    public VoucherServiceImpl(
            PlatformVoucherRepository platformVoucherRepository,
            PlatformVoucherRedemptionRepository platformVoucherRedemptionRepository,
            ShopVoucherRepository shopVoucherRepository,
            ShopVoucherRedemptionRepository shopVoucherRedemptionRepository,
            UserPlatformVoucherRepository userPlatformVoucherRepository,
            UserRepository userRepository,
            ShopRepository shopRepository,
            PlatformVoucherConverter platformVoucherConverter,
            PlatformVoucherRedemptionConverter platformVoucherRedemptionConverter,
            ShopVoucherConverter shopVoucherConverter,
            ShopVoucherRedemptionConverter shopVoucherRedemptionConverter,
            UserPlatformVoucherConverter userPlatformVoucherConverter) {
        this.platformVoucherRepository = platformVoucherRepository;
        this.platformVoucherRedemptionRepository = platformVoucherRedemptionRepository;
        this.shopVoucherRepository = shopVoucherRepository;
        this.shopVoucherRedemptionRepository = shopVoucherRedemptionRepository;
        this.userPlatformVoucherRepository = userPlatformVoucherRepository;
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.platformVoucherConverter = platformVoucherConverter;
        this.platformVoucherRedemptionConverter = platformVoucherRedemptionConverter;
        this.shopVoucherConverter = shopVoucherConverter;
        this.shopVoucherRedemptionConverter = shopVoucherRedemptionConverter;
        this.userPlatformVoucherConverter = userPlatformVoucherConverter;
    }

    @Override
    public List<UserPlatformVoucherResponse> getUserPlatformVouchers(Long userId) {
        getUser(userId);
        List<UserPlatformVoucher> userPlatformVouchers = userPlatformVoucherRepository.findByUserId(userId);
        return userPlatformVoucherConverter.toResponseList(userPlatformVouchers);
    }

    @Override
    public UserPlatformVoucherResponse getUserPlatformVoucherById(Long userId, Long allocationId) {
        getUser(userId);
        UserPlatformVoucher userPlatformVoucher =
                userPlatformVoucherRepository.findByUserIdAndId(userId, allocationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        return userPlatformVoucherConverter.toResponse(userPlatformVoucher);
    }

    @Override
    public List<ShopVoucherResponse> getShopVouchers(Long shopId) {
        getShop(shopId);
        List<ShopVoucher> shopVouchers = shopVoucherRepository.findByShopId(shopId);
        return shopVoucherConverter.toResponseList(shopVouchers);
    }

    @Override
    public ShopVoucherResponse getShopVoucherById(Long shopId, Long voucherId) {
        getShop(shopId);
        ShopVoucher shopVoucher = shopVoucherRepository.findByIdAndShopId(voucherId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        return shopVoucherConverter.toResponse(shopVoucher);
    }

    @Override
    @Transactional
    public PlatformVoucherResponse createPlatformVoucher(
            PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucher platformVoucher = platformVoucherConverter.toEntity(platformVoucherRequest);
        platformVoucher = platformVoucherRepository.save(platformVoucher);
        return platformVoucherConverter.toResponse(platformVoucher);
    }

    @Override
    public List<PlatformVoucherResponse> getPlatformVouchers() {
        List<PlatformVoucher> platformVouchers = platformVoucherRepository.findAll();
        return platformVoucherConverter.toResponseList(platformVouchers);
    }

    @Override
    public PlatformVoucherResponse getPlatformVoucherById(Long voucherId) {
        PlatformVoucher platformVoucher = platformVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        return platformVoucherConverter.toResponse(platformVoucher);
    }

    @Override
    @Transactional
    public PlatformVoucherResponse updatePlatformVoucher(
            Long voucherId,
            PlatformVoucherRequest platformVoucherRequest) {
        PlatformVoucher platformVoucher = platformVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        platformVoucherConverter.updateEntity(platformVoucherRequest, platformVoucher);
        platformVoucher = platformVoucherRepository.save(platformVoucher);
        return platformVoucherConverter.toResponse(platformVoucher);
    }

    @Override
    @Transactional
    public void deletePlatformVoucher(Long voucherId) {
        PlatformVoucher platformVoucher = platformVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        platformVoucherRepository.delete(platformVoucher);
    }

    @Override
    public List<UserPlatformVoucherResponse> getPlatformVoucherAllocations(Long voucherId) {
        getPlatformVoucher(voucherId);
        List<UserPlatformVoucher> allocations = userPlatformVoucherRepository.findByPlatformVoucherId(
                voucherId
        );
        return userPlatformVoucherConverter.toResponseList(allocations);
    }

    @Override
    public List<PlatformVoucherRedemptionResponse> getPlatformVoucherRedemptions(Long voucherId) {
        getPlatformVoucher(voucherId);
        List<PlatformVoucherRedemption> redemptions =
                platformVoucherRedemptionRepository.findByPlatformVoucherId(voucherId);
        return platformVoucherRedemptionConverter.toResponseList(redemptions);
    }

    @Override
    @Transactional
    public ShopVoucherResponse createShopVoucher(Long userId, ShopVoucherRequest shopVoucherRequest) {
        getUser(userId);
        Shop shop = getShopByOwnerId(userId);
        ShopVoucher shopVoucher = shopVoucherConverter.toEntity(shopVoucherRequest);
        shopVoucher.setShop(shop);
        shopVoucher = shopVoucherRepository.save(shopVoucher);
        return shopVoucherConverter.toResponse(shopVoucher);
    }

    @Override
    public List<ShopVoucherResponse> getShopVouchersByOwnerId(Long userId) {
        getUser(userId);
        getShopByOwnerId(userId);
        return shopVoucherConverter.toResponseList(shopVoucherRepository.findByShopOwnerId(userId));
    }

    @Override
    public ShopVoucherResponse getShopVoucherByOwnerIdAndId(Long userId, Long voucherId) {
        getUser(userId);
        getShopByOwnerId(userId);
        ShopVoucher shopVoucher = shopVoucherRepository.findByShopOwnerIdAndId(userId, voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        return shopVoucherConverter.toResponse(shopVoucher);
    }

    @Override
    @Transactional
    public ShopVoucherResponse updateShopVoucher(
            Long userId,
            Long voucherId,
            ShopVoucherRequest shopVoucherRequest) {
        getUser(userId);
        getShopByOwnerId(userId);
        ShopVoucher shopVoucher = shopVoucherRepository.findByShopOwnerIdAndId(userId, voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        shopVoucherConverter.updateEntity(shopVoucherRequest, shopVoucher);
        shopVoucher = shopVoucherRepository.save(shopVoucher);
        return shopVoucherConverter.toResponse(shopVoucher);
    }

    @Override
    @Transactional
    public void deleteShopVoucher(Long userId, Long voucherId) {
        getUser(userId);
        getShopByOwnerId(userId);
        ShopVoucher shopVoucher = shopVoucherRepository.findByShopOwnerIdAndId(userId, voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        shopVoucherRepository.delete(shopVoucher);
    }

    @Override
    public List<ShopVoucherRedemptionResponse> getShopVoucherRedemptions(Long userId, Long voucherId) {
        getUser(userId);
        getShopByOwnerId(userId);
        shopVoucherRepository.findByShopOwnerIdAndId(userId, voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        List<ShopVoucherRedemption> redemptions =
                shopVoucherRedemptionRepository.findByShopVoucherShopOwnerIdAndShopVoucherId(
                        userId,
                        voucherId
                );
        return redemptions.stream().map(shopVoucherRedemptionConverter::toResponse).toList();
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Shop getShop(Long shopId) {
        return shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }

    private Shop getShopByOwnerId(Long userId) {
        return shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }

    private PlatformVoucher getPlatformVoucher(Long voucherId) {
        return platformVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
    }
}
