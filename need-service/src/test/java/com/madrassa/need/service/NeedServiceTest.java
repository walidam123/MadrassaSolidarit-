package com.madrassa.need.service;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import com.madrassa.need.dto.CreateNeedRequest;
import com.madrassa.need.dto.NeedResponse;
import com.madrassa.need.entity.Category;
import com.madrassa.need.entity.Need;
import com.madrassa.need.exception.ApiException;
import com.madrassa.need.repository.CategoryRepository;
import com.madrassa.need.repository.NeedRepository;
import com.madrassa.need.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NeedServiceTest {

    @Mock
    private NeedRepository needRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @InjectMocks
    private NeedService needService;

    private final UUID structureId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private Category category;

    @BeforeEach
    void setUp() {
        category = new Category("Livres", "Manuels");
        category.setId(categoryId);
    }

    private AuthenticatedUser approved() {
        return new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "APPROVED");
    }

    private CreateNeedRequest request(boolean financial, BigDecimal target) {
        return new CreateNeedRequest("Manuels CP", "desc", categoryId, 30, financial, target,
                "Souss", "Taroudant", "Taroudant", PriorityLevel.HIGH);
    }

    private void stubSave() {
        when(needRepository.save(any(Need.class))).thenAnswer(inv -> {
            Need n = inv.getArgument(0);
            n.setId(UUID.randomUUID());
            return n;
        });
    }

    @Test
    void create_approvedBeneficiary_publishesOpenNeed() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        stubSave();

        NeedResponse res = needService.create(approved(), request(false, null));

        assertEquals(NeedStatus.OPEN, res.status());
        assertEquals(structureId, res.beneficiaryStructureId());
        assertEquals(0, res.coveredQuantity());
        assertEquals(30, res.remainingQuantity());
        assertNull(res.targetAmount());
        assertEquals(PriorityLevel.HIGH, res.priority());
    }

    @Test
    void create_withFinancialTarget_keepsTargetAmount() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        stubSave();

        NeedResponse res = needService.create(approved(), request(true, new BigDecimal("1500.00")));

        assertEquals(new BigDecimal("1500.00"), res.remainingAmount());
    }

    @Test
    void create_pendingStructure_isForbidden() {
        AuthenticatedUser pending = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "PENDING");
        ApiException ex = assertThrows(ApiException.class, () -> needService.create(pending, request(false, null)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(needRepository, never()).save(any());
    }

    @Test
    void create_rejectedStructure_isForbidden() {
        AuthenticatedUser rejected = new AuthenticatedUser(UUID.randomUUID(), "BENEFICIARY", structureId, "REJECTED");
        assertThrows(ApiException.class, () -> needService.create(rejected, request(false, null)));
    }

    @Test
    void create_unknownCategory_isBadRequest() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> needService.create(approved(), request(false, null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void create_inactiveCategory_isBadRequest() {
        category.setActive(false);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        assertThrows(ApiException.class, () -> needService.create(approved(), request(false, null)));
    }

    @Test
    void create_financialWithoutTarget_isBadRequest() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        ApiException ex = assertThrows(ApiException.class, () -> needService.create(approved(), request(true, null)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(needRepository, never()).save(any());
    }

    @Test
    void get_unknownNeed_isNotFound() {
        UUID id = UUID.randomUUID();
        when(needRepository.findById(id)).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> needService.get(id));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void create_savesNeedLinkedToTokenStructure() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        stubSave();
        needService.create(approved(), request(false, null));
        ArgumentCaptor<Need> captor = ArgumentCaptor.forClass(Need.class);
        verify(needRepository).save(captor.capture());
        assertEquals(structureId, captor.getValue().getBeneficiaryStructureId());
    }
}
