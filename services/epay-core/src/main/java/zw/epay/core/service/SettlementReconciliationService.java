package zw.epay.core.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.SettlementExceptionResponse;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;
import java.math.BigDecimal;
import java.util.*;

@Service
public class SettlementReconciliationService {
 private final SettlementBatchRepository batches; private final SettlementItemRepository items; private final SettlementExceptionRepository exceptions; private final ProviderTransactionRepository providerTransactions;
 public SettlementReconciliationService(SettlementBatchRepository batches,SettlementItemRepository items,SettlementExceptionRepository exceptions,ProviderTransactionRepository providerTransactions){this.batches=batches;this.items=items;this.exceptions=exceptions;this.providerTransactions=providerTransactions;}
 @Transactional public List<SettlementExceptionResponse> reconcile(String ref){
  var b=batches.findByBatchReference(ref).orElseThrow(()->new IllegalArgumentException("SETTLEMENT_BATCH_NOT_FOUND"));var rows=items.findByBatchId(b.getId());var out=new ArrayList<SettlementExceptionResponse>();
  BigDecimal gross=rows.stream().map(SettlementItem::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add),fees=rows.stream().map(SettlementItem::getFeeAmount).reduce(BigDecimal.ZERO,BigDecimal::add),net=rows.stream().map(SettlementItem::getNetAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  check(b,"GROSS_AMOUNT_MISMATCH",b.getGrossAmount(),gross,null,out);check(b,"FEE_AMOUNT_MISMATCH",b.getFeeAmount(),fees,null,out);check(b,"NET_AMOUNT_MISMATCH",b.getNetAmount(),net,null,out);
  if(b.getItemCount()!=rows.size())check(b,"ITEM_COUNT_MISMATCH",BigDecimal.valueOf(b.getItemCount()),BigDecimal.valueOf(rows.size()),null,out);
  for(var i:rows){var pts=providerTransactions.findByInternalReference(i.getPaymentId().toString());if(pts.isEmpty())continue;for(var pt:pts){if(pt.getAmount().compareTo(i.getAmount())!=0)check(b,"PROVIDER_AMOUNT_MISMATCH",i.getAmount(),pt.getAmount(),i.getPaymentId(),out);if(!i.getCurrencyCode().equals(pt.getCurrencyCode()))check(b,"PROVIDER_CURRENCY_MISMATCH",null,null,i.getPaymentId(),out);if(!"COMPLETED".equals(pt.getStatus())&&!"SETTLED".equals(pt.getStatus()))check(b,"PROVIDER_STATUS_MISMATCH",null,null,i.getPaymentId(),out);}}
  return out;
 }
 private void check(SettlementBatch b,String type,BigDecimal expected,BigDecimal actual,UUID tx,List<SettlementExceptionResponse> out){if(expected!=null&&actual!=null&&expected.compareTo(actual)==0)return;var existing=exceptions.findByBatchId(b.getId()).stream().filter(e->e.getExceptionType().equals(type)&&"OPEN".equals(e.getStatus())&&Objects.equals(e.getBatchId(),b.getId())).findFirst().orElse(null);if(existing==null)existing=exceptions.save(new SettlementException(b.getId(),tx,type,expected,actual,"Settlement reconciliation exception: "+type));out.add(map(existing));}
 private SettlementExceptionResponse map(SettlementException e){return new SettlementExceptionResponse(e.getId(),e.getExceptionReference(),e.getBatchId(),e.getExceptionType(),e.getExpectedAmount(),e.getActualAmount(),e.getStatus(),e.getDetails(),e.getResolvedAt());}
}
