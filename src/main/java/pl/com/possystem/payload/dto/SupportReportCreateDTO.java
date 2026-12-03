package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SupportReportCreateDTO {
    @NotBlank
    @Size(max = 200)
    private String title;
    @NotBlank
    @Size(max = 5000)
    private String description;
}
