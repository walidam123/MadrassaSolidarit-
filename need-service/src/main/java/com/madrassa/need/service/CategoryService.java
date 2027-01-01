package com.madrassa.need.service;

import com.madrassa.need.dto.CategoryRequest;
import com.madrassa.need.dto.CategoryResponse;
import com.madrassa.need.entity.Category;
import com.madrassa.need.exception.ApiException;
import com.madrassa.need.repository.CategoryRepository;
import com.madrassa.need.repository.NeedRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final NeedRepository needRepository;

    public CategoryService(CategoryRepository categoryRepository, NeedRepository needRepository) {
        this.categoryRepository = categoryRepository;
        this.needRepository = needRepository;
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

    @Transactional(readOnly = true)
    public Page<CategoryResponse> listAllPaged(Pageable pageable) {
        return categoryRepository.findAll(pageable).map(CategoryResponse::from);
    }

    /** CU-27 : creation d'une categorie (ADMIN). */
    @Transactional
    public CategoryResponse create(CategoryRequest req) {
        String name = req.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("Une catégorie portant ce nom existe déjà.");
        }
        String desc = req.description() != null ? req.description().trim() : null;
        return CategoryResponse.from(categoryRepository.save(new Category(name, desc)));
    }

    /** CU-27 : modification d'une categorie (ADMIN). */
    @Transactional
    public CategoryResponse update(UUID id, CategoryRequest req) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Catégorie introuvable."));
        String name = req.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw ApiException.conflict("Une autre catégorie porte déjà ce nom.");
        }
        c.setName(name);
        c.setDescription(req.description() != null ? req.description().trim() : null);
        return CategoryResponse.from(categoryRepository.save(c));
    }

    /** CU-27 : suppression logique si aucun besoin n'utilise la categorie (ADMIN). */
    @Transactional
    public void delete(UUID id) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Catégorie introuvable."));
        long linkedNeeds = needRepository.countByCategoryId(id);
        if (linkedNeeds > 0) {
            throw ApiException.conflict("Catégorie utilisée par " + linkedNeeds
                    + " besoin(s) : désactivez-la plutôt que de la supprimer.");
        }
        c.setActive(false);
        c.setName("deleted-" + System.currentTimeMillis() + "-" + c.getName());
        c.setDeleted(true);
        categoryRepository.save(c);
    }

    /** CU-27 : active ou desactive une categorie (ADMIN). */
    @Transactional
    public CategoryResponse toggleActive(UUID id) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Catégorie introuvable."));
        c.setActive(!c.isActive());
        return CategoryResponse.from(categoryRepository.save(c));
    }
}
