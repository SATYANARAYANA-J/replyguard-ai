package com.aireply.dto;

public record ProtectionCheckTrace(
        String checkName,
        String status,
        String detail
) {}
