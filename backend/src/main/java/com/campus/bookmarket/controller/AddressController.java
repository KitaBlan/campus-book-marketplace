package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.AddressRequest;
import com.campus.bookmarket.entity.Address;
import com.campus.bookmarket.service.AddressService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<List<Address>> list() {
        return Result.ok(addressService.list(CurrentUser.id()));
    }

    @PostMapping
    public Result<Address> save(@Valid @RequestBody AddressRequest req) {
        return Result.ok(addressService.save(CurrentUser.id(), req));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AddressRequest req) {
        addressService.update(CurrentUser.id(), id, req);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        addressService.delete(CurrentUser.id(), id);
        return Result.ok();
    }

    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        addressService.setDefault(CurrentUser.id(), id);
        return Result.ok();
    }
}
