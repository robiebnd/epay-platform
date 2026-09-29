package zw.epay.core.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.*;
import zw.epay.core.domain.Beneficiary;
import zw.epay.core.repository.*;
import java.util.*;
@Service
public class BeneficiaryService {
 private final BeneficiaryRepository repo;
 private final WalletLookupRepository wallets;
 public BeneficiaryService(BeneficiaryRepository repo,WalletLookupRepository wallets){this.repo=repo;this.wallets=wallets;}
 @Transactional(readOnly=true)
 public List<BeneficiaryResponse> list(UUID customerId){
  return repo.findByCustomerIdAndStatusOrderByNicknameAsc(customerId,"ACTIVE").stream()
   .map(b->new BeneficiaryResponse(b.getId().toString(),b.getWalletNumber(),b.getNickname(),b.getStatus())).toList();
 }
}