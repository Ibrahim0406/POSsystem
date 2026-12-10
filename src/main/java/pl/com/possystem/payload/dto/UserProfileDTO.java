package pl.com.possystem.payload.dto;

import lombok.Data;

@Data
public class UserProfileDTO {

    private Long id;

    private String fullName;

    private String email;

    private String phone;
}
