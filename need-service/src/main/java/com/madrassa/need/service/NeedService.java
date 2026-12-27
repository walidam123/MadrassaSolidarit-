package com.madrassa.need.service;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import com.madrassa.need.dto.CreateNeedRequest;
import com.madrassa.need.dto.NeedResponse;
import com.madrassa.need.dto.NeedStatsResponse;
import com.madrassa.need.entity.Category;
import com.madrassa.need.entity.Need;
import com.madrassa.need.exception.ApiException;
import com.madrassa.need.repository.CategoryRepository;
import com.madrassa.need.repository.NeedRepository;
import com.madrassa.need.repository.NeedSpecifications;
import com.madrassa.need.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class NeedService {

    private final NeedRepository needRepository;
    private final CategoryRepository categoryRepository;

    public NeedService(NeedRepository needRepository, CategoryRepository categoryRepository) {
        this.needRepository = needRepository;
        this.categoryRepository = categoryRepository;
    }

    /** RF-06 / RG-01 : publication reservee aux structures beneficiaires APPROVED. */
    @Transactional
    public NeedResponse create(AuthenticatedUser user, CreateNeedRequest req) {
        if (!user.isApprovedBeneficiary()) {
            throw ApiException.forbidden("Seule une structure beneficiaire validee (APPROVED) peut publier un besoin");
        }
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> ApiException.badRequest("Categorie inconnue"));
        if (!category.isActive()) {
            throw ApiException.badRequest("Categorie desactivee");
        }
        if (req.acceptsFinancial() && (req.targetAmount() == null || req.targetAmount().compareTo(BigDecimal.ZERO) <= 0)) {
            throw ApiException.badRequest("Un montant cible est obligatoire pour un besoin finance");
        }

        Need need = new Need();
        need.setBeneficiaryStructureId(user.structureId());
        need.setBeneficiaryStructureName(user.structureName());
        need.setCategory(category);
        need.setTitle(req.title().trim());
        need.setDescription(req.description());
        need.setRequiredQuantity(req.requiredQuantity());
        need.setAcceptsFinancial(req.acceptsFinancial());
        need.setTargetAmount(req.acceptsFinancial() ? req.targetAmount() : null);
        need.setRegion(req.region().trim());
        need.setProvince(req.province());
        need.setCity(req.city().trim());
        need.setPriority(req.priority() != null ? req.priority() : PriorityLevel.MEDIUM);
        need.setStatus(NeedStatus.OPEN);
        return NeedResponse.from(needRepository.save(need));
    }

    /** RF-07 : recherche paginee + filtres combinables. */
    @Transactional(readOnly = true)
    public Page<NeedResponse> search(UUID categoryId, String region, String province, NeedStatus status,
                                     PriorityLevel priority, Boolean acceptsFinancial, String keyword,
                                     Pageable pageable) {
        return search(null, categoryId, region, province, status, priority, acceptsFinancial, keyword, pageable);
    }

    @Transactional(readOnly = true)
    public Page<NeedResponse> search(UUID structureId, UUID categoryId, String region, String province,
                                     NeedStatus status, PriorityLevel priority, Boolean acceptsFinancial,
                                     String keyword, Pageable pageable) {
        return needRepository
                .findAll(NeedSpecifications.withFilters(structureId, categoryId, region, province, status, priority,
                        acceptsFinancial, keyword), pageable)
                .map(NeedResponse::from);
    }

    @Transactional(readOnly = true)
    public NeedResponse get(UUID id) {
        return needRepository.findById(id).map(NeedResponse::from)
                .orElseThrow(() -> ApiException.notFound("Besoin introuvable"));
    }

    /** RF-10 / CU-15 : annulation autorisee uniquement tant qu'aucun don n'a couvert le besoin. */
    @Transactional
    public NeedResponse cancel(UUID id, AuthenticatedUser user) {
        Need need = needRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Besoin introuvable"));
        boolean isAdmin = "ADMIN".equals(user.role());
        boolean isOwner = "BENEFICIARY".equals(user.role())
                && user.structureId() != null
                && user.structureId().equals(need.getBeneficiaryStructureId());
        if (!isAdmin && !isOwner) {
            throw ApiException.forbidden("Vous ne pouvez annuler que les besoins de votre structure");
        }
        if (need.getCoveredQuantity() > 0 || need.getCollectedAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw ApiException.conflict("Annulation impossible : des dons sont deja lies a ce besoin");
        }
        need.cancel();
        return NeedResponse.from(needRepository.save(need));
    }

    @Transactional(readOnly = true)
    public NeedStatsResponse getStats() {
        List<Need> all = needRepository.findAll();
        long open = all.stream().filter(n -> n.getStatus() == NeedStatus.OPEN).count();
        long partial = all.stream().filter(n -> n.getStatus() == NeedStatus.PARTIALLY_COVERED).count();
        long satisfied = all.stream().filter(n -> n.getStatus() == NeedStatus.SATISFIED).count();
        long coveredUnits = all.stream().mapToLong(Need::getCoveredQuantity).sum();
        BigDecimal collectedMad = all.stream().map(Need::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, List<Need>> byRegMap = all.stream()
                .collect(Collectors.groupingBy(n -> n.getRegion() != null ? n.getRegion() : "Non specifiee"));
        List<NeedStatsResponse.RegionStat> byRegion = byRegMap.entrySet().stream()
                .map(e -> new NeedStatsResponse.RegionStat(
                        e.getKey(),
                        e.getValue().size(),
                        e.getValue().stream().filter(n -> n.getStatus() == NeedStatus.SATISFIED).count(),
                        e.getValue().stream().filter(n -> n.getStatus() == NeedStatus.OPEN
                                || n.getStatus() == NeedStatus.PARTIALLY_COVERED).count()))
                .sorted(Comparator.comparingLong(NeedStatsResponse.RegionStat::totalNeeds).reversed())
                .toList();

        Map<String, List<Need>> byCatMap = all.stream()
                .collect(Collectors.groupingBy(n -> n.getCategory().getName()));
        List<NeedStatsResponse.CategoryStat> byCategory = byCatMap.entrySet().stream()
                .map(e -> new NeedStatsResponse.CategoryStat(
                        e.getKey(),
                        e.getValue().size(),
                        e.getValue().stream().mapToLong(Need::getCoveredQuantity).sum(),
                        e.getValue().stream().map(Need::getCollectedAmount).reduce(BigDecimal.ZERO, BigDecimal::add)))
                .sorted(Comparator.comparingLong(NeedStatsResponse.CategoryStat::totalNeeds).reversed())
                .toList();

        return new NeedStatsResponse(all.size(), open, partial, satisfied, coveredUnits, collectedMad,
                byRegion, byCategory);
    }
}
