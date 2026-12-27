package com.madrassa.need.service;

import com.madrassa.need.dto.CategoryRequest;
import com.madrassa.need.dto.CategoryResponse;
import com.madrassa.need.entity.Category;
import com.madrassa.need.exception.ApiException;
import com.madrassa.need.repository.CategoryRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActive() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream().map(CategoryResponse::from).toList();
    }

    /** CU-27 : creation d'une categorie (ADMIN). */
    @Transactional
    public CategoryResponse create(CategoryRequest req) {
        if (categoryRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw ApiException.conflict("Cette categorie existe deja");
        }
        return CategoryResponse.from(categoryRepository.save(new Category(req.name().trim(), req.description())));
    }

    /** CU-27 : active ou desactive une categorie (ADMIN). */
    @Transactional
    public CategoryResponse toggleActive(UUID id) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Categorie introuvable"));
        c.setActive(!c.isActive());
        return CategoryResponse.from(categoryRepository.save(c));
    }
}
