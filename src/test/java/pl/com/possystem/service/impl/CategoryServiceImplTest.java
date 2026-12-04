package pl.com.possystem.service.impl;

import org.junit.jupiter.api.Test;
import pl.com.possystem.entity.Category;
import pl.com.possystem.entity.Store;
import pl.com.possystem.entity.User;
import pl.com.possystem.payload.dto.CategoryDTO;
import pl.com.possystem.repository.CategoryRepository;
import pl.com.possystem.repository.StoreRepository;
import pl.com.possystem.service.TenantAccess;
import pl.com.possystem.service.UserService;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CategoryServiceImplTest {

    @Test
    void returnsCategoryIdsWhenListingCategoriesForStore() throws Exception {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        StoreRepository storeRepository = mock(StoreRepository.class);
        UserService userService = mock(UserService.class);
        TenantAccess tenantAccess = mock(TenantAccess.class);
        CategoryServiceImpl categoryService = new CategoryServiceImpl(
                categoryRepository, userService, storeRepository, tenantAccess);
        User actor = new User();
        Store store = store(12L);
        Category category = Category.builder()
                .id(34L)
                .name("Drinks")
                .store(store)
                .build();
        when(storeRepository.findById(12L)).thenReturn(Optional.of(store));
        when(userService.getCurrentUser()).thenReturn(actor);
        when(categoryRepository.findByStoreId(12L)).thenReturn(List.of(category));

        List<CategoryDTO> result = categoryService.getCategoriesByStore(12L);

        assertEquals(1, result.size());
        assertEquals(34L, result.get(0).getId());
        assertEquals("Drinks", result.get(0).getName());
        assertEquals(12L, result.get(0).getStoreId());
        verify(tenantAccess).requireStoreAccess(actor, store);
    }

    @Test
    void returnsCategoryIdWhenCreatingCategory() throws Exception {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        StoreRepository storeRepository = mock(StoreRepository.class);
        UserService userService = mock(UserService.class);
        TenantAccess tenantAccess = mock(TenantAccess.class);
        CategoryServiceImpl categoryService = new CategoryServiceImpl(
                categoryRepository, userService, storeRepository, tenantAccess);
        User actor = new User();
        Store store = store(12L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(storeRepository.findById(12L)).thenReturn(Optional.of(store));
        when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {
            Category category = invocation.getArgument(0);
            category.setId(34L);
            return category;
        });

        CategoryDTO request = CategoryDTO.builder().name("Drinks").storeId(12L).build();
        CategoryDTO result = categoryService.createCategory(request);

        assertEquals(34L, result.getId());
        assertEquals("Drinks", result.getName());
        assertEquals(12L, result.getStoreId());
        verify(tenantAccess).requireStoreManagement(actor, store);
    }

    @Test
    void returnsCategoryIdWhenUpdatingCategoryById() throws Exception {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        StoreRepository storeRepository = mock(StoreRepository.class);
        UserService userService = mock(UserService.class);
        TenantAccess tenantAccess = mock(TenantAccess.class);
        CategoryServiceImpl categoryService = new CategoryServiceImpl(
                categoryRepository, userService, storeRepository, tenantAccess);
        User actor = new User();
        Store store = store(12L);
        Category existing = Category.builder()
                .id(34L)
                .name("Old name")
                .store(store)
                .build();
        when(categoryRepository.findById(34L)).thenReturn(Optional.of(existing));
        when(categoryRepository.save(existing)).thenReturn(existing);
        when(userService.getCurrentUser()).thenReturn(actor);

        CategoryDTO request = CategoryDTO.builder().name("New name").build();
        CategoryDTO result = categoryService.updateCategory(34L, request);

        assertEquals(34L, result.getId());
        assertEquals("New name", result.getName());
        assertEquals(12L, result.getStoreId());
        verify(categoryRepository).findById(34L);
        verify(tenantAccess).requireStoreManagement(actor, store);
    }

    @Test
    void deletesCategoryByIdAfterCheckingStoreManagement() throws Exception {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        UserService userService = mock(UserService.class);
        TenantAccess tenantAccess = mock(TenantAccess.class);
        User actor = new User();
        Store store = store(12L);
        Category category = Category.builder().id(34L).store(store).build();
        when(categoryRepository.findById(34L)).thenReturn(Optional.of(category));
        when(userService.getCurrentUser()).thenReturn(actor);
        CategoryServiceImpl categoryService = new CategoryServiceImpl(
                categoryRepository, userService, mock(StoreRepository.class), tenantAccess);

        categoryService.deleteCategory(34L);

        verify(categoryRepository).findById(34L);
        verify(categoryRepository).deleteById(34L);
        verify(tenantAccess).requireStoreManagement(actor, store);
    }

    private static Store store(Long id) {
        Store store = new Store();
        store.setId(id);
        return store;
    }
}
