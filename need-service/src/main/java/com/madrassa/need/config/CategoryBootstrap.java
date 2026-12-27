package com.madrassa.need.config;

import com.madrassa.need.entity.Category;
import com.madrassa.need.repository.CategoryRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Categories de base (CdCF : fournitures, livres, informatique, equipements) si la table est vide. */
@Component
public class CategoryBootstrap implements ApplicationRunner {

    private final CategoryRepository categoryRepository;

    public CategoryBootstrap(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (categoryRepository.count() > 0) {
            return;
        }
        categoryRepository.saveAll(List.of(
                new Category("Fournitures scolaires", "Cahiers, stylos, cartables, trousses"),
                new Category("Livres et manuels", "Manuels scolaires et livres de lecture"),
                new Category("Materiel informatique", "Ordinateurs, tablettes, accessoires"),
                new Category("Equipements", "Mobilier et equipements de classe")));
    }
}
