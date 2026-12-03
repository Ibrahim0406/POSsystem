package pl.com.possystem.entity;


import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Embeddable
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreContact {

    @Size(max = 255)
    private String address;

    @Size(max = 255)
    private String phone;

    @Email
    @Size(max = 255)
    private String email;
}
