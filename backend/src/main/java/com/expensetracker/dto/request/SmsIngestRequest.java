package com.expensetracker.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SmsIngestRequest {

    /** SMS sender id, e.g. "AD-SBIUPI" or "JM-AXISBK". */
    @NotBlank
    private String sender;

    @NotBlank
    private String body;

    /** When the phone received it. Defaults to now if the forwarder omits it. */
    private LocalDateTime receivedAt;
}
