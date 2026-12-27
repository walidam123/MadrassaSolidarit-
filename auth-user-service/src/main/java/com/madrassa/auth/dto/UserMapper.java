package com.madrassa.auth.dto;

import com.madrassa.auth.entity.BeneficiaryStructure;
import com.madrassa.auth.entity.User;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                u.getRole(), u.isEnabled(), toResponse(u.getStructure()));
    }

    public static StructureResponse toResponse(BeneficiaryStructure s) {
        if (s == null) {
            return null;
        }
        return new StructureResponse(s.getId(), s.getName(), s.getType(), s.getRegion(), s.getProvince(),
                s.getCity(), s.getAddress(), s.getDocumentUrl(), s.getDescription(), s.getValidationStatus(),
                s.getRejectionReason());
    }
}