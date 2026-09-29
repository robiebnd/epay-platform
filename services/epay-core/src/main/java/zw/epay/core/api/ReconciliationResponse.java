package zw.epay.core.api;

import java.util.List;

public record ReconciliationResponse(
    boolean balanced,
    int checkedTransactions,
    int checkedJournalEntries,
    List<ReconciliationIssueResponse> issues
) {}
