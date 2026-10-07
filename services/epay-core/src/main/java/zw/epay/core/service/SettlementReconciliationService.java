package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.api.SettlementExceptionResponse; import zw.epay.core.domain.*; import zw.epay.core.repository.*;
import java.math.BigDecimal; import java.util.*; import java.util.stream.Collectors;
@Service public class SettlementReconciliationService {
 private final SettlementBatchRepository batches; private final SettlementItemRepository items; private final SettlementExceptionRepository exceptions;
 public SettlementReconciliationService(SettlementBatchRepository batches,SettlementItemRepository items,SettlementExceptionRepository exceptions){this.batches=batches;this.items=items;this.exceptions=exceptions;}
 @Transactional public List<SettlementExceptionResponse> reconcile(String ref){
  var b=batches.findByBatchReference(ref).orElseThrow(()->new IllegalArgumentException("SETTLEMENT_BATCH_NOT_FOUND"));
  var rows=items.findByBatchId(b.getId()); var out=new ArrayList<SettlementExceptionResponse>();
  BigDecimal gross=rows.stream().map(SettlementItem::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal fees=rows.stream().map(SettlementItem::getFeeAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal net=rows.stream().map(SettlementItem::getNetAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  check(b, "GROSS_AMOUNT_MISMATCH", b.getGrossAmount(), gross, out);
  check(b, "FEE_AMOUNT_MISMATCH", b.getFeeAmount(), fees, out);
  check(b, "NET_AMOUNT_MISMATCH", b.getNetAmount(), net, out);
  if(b.getItemCount()!=rows.size()) check(b,"ITEM_COUNT_MISMATCH",BigDecimal.valueOf(b.getItemCount()),BigDecimal.valueOf(rows.size()),out);
  return out;
 }
 private void check(SettlementBatch b,String type,BigDecimal expected,BigDecimal actual,List<SettlementExceptionResponse> out){
  if(expected.compareTo(actual)==0)return;
  var existing=exceptions.findByBatchId(b.getId()).stream().filter(e->e.getExceptionType().equals(type)&&"OPEN".equals(e.getStatus())).findFirst().orElse(null);
  if(existing==null) existing=exceptions.save(new SettlementException(b.getId(),null,type,expected,actual,"Settlement batch totals do not match settlement items"));
  out.add(map(existing));
 }
 private SettlementExceptionResponse map(SettlementException e){return new SettlementExceptionResponse(e.getId(),e.getExceptionReference(),e.getBatchId(),e.getExceptionType(),e.getExpectedAmount(),e.getActualAmount(),e.getStatus(),e.getDetails(),e.getResolvedAt());}
}