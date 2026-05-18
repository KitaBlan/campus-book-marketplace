package com.campusbook.service;

import com.campusbook.entity.Address;
import java.util.List;

public interface AddressService {
    List<Address> getAddresses(Long userId);
    Address getAddressById(Long id, Long userId);
    Address createAddress(Long userId, Address address);
    Address updateAddress(Long id, Long userId, Address address);
    void deleteAddress(Long id, Long userId);
    void setDefault(Long id, Long userId);
}
