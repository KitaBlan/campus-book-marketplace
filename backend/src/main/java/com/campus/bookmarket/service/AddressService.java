package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.AddressRequest;
import com.campus.bookmarket.entity.Address;
import com.campus.bookmarket.mapper.AddressMapper;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private static final int MAX_ADDRESSES = 20;

    private final AddressMapper addressMapper;

    public List<Address> list(Long userId) {
        return addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId).orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getCreatedAt));
    }

    @Transactional
    public Address save(Long userId, AddressRequest req) {
        long count = addressMapper.selectCount(new LambdaQueryWrapper<Address>().eq(Address::getUserId, userId));
        if (count >= MAX_ADDRESSES) {
            throw new BusinessException("最多保存 {0} 个收货地址", MAX_ADDRESSES);
        }
        Address address = new Address();
        apply(address, req);
        address.setUserId(userId);
        boolean makeDefault = Boolean.TRUE.equals(req.getIsDefault()) || count == 0;
        if (makeDefault) {
            clearDefault(userId);
        }
        address.setIsDefault(makeDefault ? 1 : 0);
        addressMapper.insert(address);
        return address;
    }

    @Transactional
    public void update(Long userId, Long id, AddressRequest req) {
        Address address = owned(userId, id);
        apply(address, req);
        if (Boolean.TRUE.equals(req.getIsDefault())) {
            clearDefault(userId);
            address.setIsDefault(1);
        }
        addressMapper.updateById(address);
    }

    @Transactional
    public void setDefault(Long userId, Long id) {
        Address address = owned(userId, id);
        clearDefault(userId);
        address.setIsDefault(1);
        addressMapper.updateById(address);
    }

    public void delete(Long userId, Long id) {
        Address address = owned(userId, id);
        addressMapper.deleteById(id);
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            // 删除默认地址后把最近创建的地址设为默认，避免结算时无地址可用
            Address next = addressMapper.selectOne(new LambdaQueryWrapper<Address>()
                    .eq(Address::getUserId, userId).orderByDesc(Address::getCreatedAt).last("LIMIT 1"));
            if (next != null) {
                next.setIsDefault(1);
                addressMapper.updateById(next);
            }
        }
    }

    /** 校验地址归属，用于下单快照 */
    public Address owned(Long userId, Long id) {
        Address address = addressMapper.selectById(id);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException(404, "地址不存在");
        }
        return address;
    }

    /** 默认地址；不存在时返回 null，表示当面交易 */
    public Address defaultOf(Long userId) {
        return addressMapper.selectOne(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId).eq(Address::getIsDefault, 1)
                .orderByDesc(Address::getId).last("LIMIT 1"));
    }

    private void apply(Address address, AddressRequest req) {
        address.setReceiver(SafeText.cleanAndTrim(req.getReceiver()));
        address.setPhone(req.getPhone());
        address.setRegion(SafeText.cleanAndTrim(req.getRegion()));
        address.setDetail(SafeText.cleanAndTrim(req.getDetail()));
    }

    private void clearDefault(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId).set(Address::getIsDefault, 0));
    }
}
