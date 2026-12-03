package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pl.com.possystem.domain.AccountStatus;

@Data
public class AccountStatusUpdateDTO {
    @NotNull
    private AccountStatus status;
}
