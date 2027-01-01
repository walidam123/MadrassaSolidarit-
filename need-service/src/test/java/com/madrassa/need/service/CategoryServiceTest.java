package com.madrassa.need.service;

import com.madrassa.need.dto.CategoryRequest;
import com.madrassa.need.dto.CategoryResponse;
import com.madrassa.need.entity.Category;
import com.madrassa.need.exception.ApiException;
import com.madrassa.need.repository.CategoryRepository;
import com.madrassa.need.repository.NeedRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private NeedRepository needRepository;
    @InjectMocks
    private CategoryService service;

    @Test
    void update_renamesCategoryWhenUnique() {
        UUID id = UUID.randomUUID();
        Category cat = new Category("Livres", "Ancienne desc");
        cat.setId(id);
        when(categoryRepository.findById(id)).thenReturn(Optional.of(cat));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Manuels scolaires", id)).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryResponse res = service.update(id, new CategoryRequest("Manuels scolaires", "Nouvelle desc"));

        assertEquals("Manuels scolaires", res.name());
        assertEquals("Nouvelle desc", res.description());
    }

    @Test
    void update_duplicateName_throwsConflict() {
        UUID id = UUID.randomUUID();
        Category cat = new Category("Livres", null);
        cat.setId(id);
        when(categoryRepository.findById(id)).thenReturn(Optional.of(cat));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Cartables", id)).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.update(id, new CategoryRequest("Cartables", null)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void delete_usedCategory_throwsConflict() {
        UUID id = UUID.randomUUID();
        Category cat = new Category("Livres", null);
        cat.setId(id);
        when(categoryRepository.findById(id)).thenReturn(Optional.of(cat));
        when(needRepository.countByCategoryId(id)).thenReturn(3L);

        ApiException ex = assertThrows(ApiException.class, () -> service.delete(id));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void delete_unusedCategory_softDeletesAndReleasesName() {
        UUID id = UUID.randomUUID();
        Category cat = new Category("Livres", null);
        cat.setId(id);
        when(categoryRepository.findById(id)).thenReturn(Optional.of(cat));
        when(needRepository.countByCategoryId(id)).thenReturn(0L);

        service.delete(id);

        assertTrue(cat.isDeleted());
        assertFalse(cat.isActive());
        assertTrue(cat.getName().startsWith("deleted-"));
        verify(categoryRepository).save(cat);
    }
}
