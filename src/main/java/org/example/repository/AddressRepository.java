
package org.example.repository;

import org.example.model.vo.Address;

import java.util.List;

/**
 * Defines persistence operations for user addresses.
 *
 * The interface is independent of the database technology.
 */
public interface AddressRepository {

    List<Address> findByUserId(String userId);

    void save(String userId, Address address);

    void update(String userId, Address address);

    /**
     * Deletes an address and, when necessary, assigns another address
     * as the user's default address in the same transaction.
     */
    void delete(
            String userId,
            String addressId,
            String newDefaultAddressId
    );

    void setDefault(String userId, String addressId);
}
