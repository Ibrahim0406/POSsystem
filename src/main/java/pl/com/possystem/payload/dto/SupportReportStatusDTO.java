package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pl.com.possystem.domain.SupportReportStatus;

@Data
public class SupportReportStatusDTO {
    @NotNull
    private SupportReportStatus status;
}
