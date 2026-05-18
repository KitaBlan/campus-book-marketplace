package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.entity.Address;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/address")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<?> getAddresses() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(addressService.getAddresses(userId));
    }

    @GetMapping("/{id}")
    public Result<?> getAddress(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(addressService.getAddressById(id, userId));
    }

    @PostMapping
    public Result<?> createAddress(@RequestBody Address address) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(addressService.createAddress(userId, address));
    }

    @PutMapping("/{id}")
    public Result<?> updateAddress(@PathVariable Long id, @RequestBody Address address) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(addressService.updateAddress(id, userId, address));
    }

    @DeleteMapping("/{id}")
    public Result<?> deleteAddress(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        addressService.deleteAddress(id, userId);
        return Result.success();
    }

    @PutMapping("/{id}/default")
    public Result<?> setDefault(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        addressService.setDefault(id, userId);
        return Result.success();
    }
}
