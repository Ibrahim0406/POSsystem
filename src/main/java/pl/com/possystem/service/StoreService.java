package pl.com.possystem.service;


import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.entity.Store;
import pl.com.possystem.entity.User;
import pl.com.possystem.exception.UserException;
import pl.com.possystem.payload.dto.StoreDTO;
import pl.com.possystem.payload.dto.StoreProfileDTO;
import pl.com.possystem.payload.dto.StoreProfileUpdateRequest;

import java.util.List;

public interface StoreService {

    StoreDTO createStore(StoreDTO storeDto, User user);

    StoreDTO getStoreById(Long id) throws Exception;

    List<StoreDTO> getAllStores() throws Exception;

    Store getStoreByAdmin() throws UserException;

    StoreDTO updateStore(Long id, StoreDTO storeDto) throws UserException;

    void deleteStore(Long id) throws UserException;

    StoreDTO getStoreByEmployee() throws UserException;

    StoreDTO moderateStore(Long id, StoreStatus status) throws UserException;

    StoreProfileDTO getCurrentStoreProfile() throws UserException;

    StoreProfileDTO updateCurrentStoreProfile(StoreProfileUpdateRequest request) throws UserException;

}
