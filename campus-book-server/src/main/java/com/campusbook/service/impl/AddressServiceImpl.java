package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campusbook.common.BusinessException;
import com.campusbook.entity.Address;
import com.campusbook.mapper.AddressMapper;
import com.campusbook.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

    private final AddressMapper addressMapper;

    @Override
    public List<Address> getAddresses(Long userId) {
        return addressMapper.selectList(
                new LambdaQueryWrapper<Address>()
                        .eq(Address::getUserId, userId)
                        .orderByDesc(Address::getIsDefault)
                        .orderByDesc(Address::getCreateTime));
    }

    @Override
    public Address getAddressById(Long id, Long userId) {
        Address addr = addressMapper.selectById(id);
        if (addr == null || !addr.getUserId().equals(userId)) {
            throw new BusinessException(404, "地址不存在");
        }
        return addr;
    }

    @Override
    @Transactional
    public Address createAddress(Long userId, Address address) {
        long count = addressMapper.selectCount(
                new LambdaQueryWrapper<Address>().eq(Address::getUserId, userId));
        address.setUserId(userId);
        if (count == 0) {
            address.setIsDefault(1);
        } else {
            if (address.getIsDefault() != null && address.getIsDefault() == 1) {
                clearDefault(userId);
            } else {
                address.setIsDefault(0);
            }
        }
        addressMapper.insert(address);
        return address;
    }

    @Override
    @Transactional
    public Address updateAddress(Long id, Long userId, Address address) {
        Address existing = addressMapper.selectById(id);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new BusinessException(404, "地址不存在");
        }
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            clearDefault(userId);
        }
        address.setId(id);
        address.setUserId(userId);
        addressMapper.updateById(address);
        return addressMapper.selectById(id);
    }

    @Override
    public void deleteAddress(Long id, Long userId) {
        Address existing = addressMapper.selectById(id);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new BusinessException(404, "地址不存在");
        }
        addressMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void setDefault(Long id, Long userId) {
        Address existing = addressMapper.selectById(id);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new BusinessException(404, "地址不存在");
        }
        clearDefault(userId);
        existing.setIsDefault(1);
        addressMapper.updateById(existing);
    }

    private void clearDefault(Long userId) {
        addressMapper.update(null,
                new LambdaUpdateWrapper<Address>()
                        .eq(Address::getUserId, userId)
                        .eq(Address::getIsDefault, 1)
                        .set(Address::getIsDefault, 0));
    }
}
