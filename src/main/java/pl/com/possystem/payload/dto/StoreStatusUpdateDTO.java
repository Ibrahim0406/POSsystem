package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pl.com.possystem.domain.StoreStatus;

@Data
public class StoreStatusUpdateDTO {
    @NotNull
    private StoreStatus status;
}
