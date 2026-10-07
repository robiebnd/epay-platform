package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.api.SettlementBatchResponse; import zw.epay.core.domain.SettlementBatch; import zw.epay.core.repository.SettlementBatchRepository; import java.time.OffsetDateTime; import java.util.UUID;
@Service public class SettlementService {
 private final SettlementBatchRepository batches; public SettlementService(SettlementBatchRepository batches){this.batches=batches;}
 @Transactional public SettlementBatchResponse open(String currency,OffsetDateTime start,OffsetDateTime end){var b=batches.save(new SettlementBatch("SET-"+UUID.randomUUID().toString().replace("-","").substring(0,18).toUpperCase(),currency,start,end));return map(b);}
 @Transactional(readOnly=true) public SettlementBatchResponse get(String ref){return map(batches.findByBatchReference(ref).orElseThrow(()->new IllegalArgumentException("SETTLEMENT_BATCH_NOT_FOUND")));}
 private SettlementBatchResponse map(SettlementBatch b){return new SettlementBatchResponse(b.getId(),b.getBatchReference(),b.getCurrencyCode(),b.getStatus());}
}