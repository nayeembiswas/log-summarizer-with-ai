package com.inovace.logsummarizer.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SummarizeRequest {

    @NotEmpty(message = "logs array must not be empty")
    @Size(max = 500, message = "Maximum 500 log entries allowed per request")
    @Valid
    private List<LogEntry> logs;
}
