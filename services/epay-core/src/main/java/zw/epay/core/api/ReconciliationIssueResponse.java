package zw.epay.core.api;

public record ReconciliationIssueResponse(
    String code,
    String resourceType,
    String resourceId,
    String detail
) {}
