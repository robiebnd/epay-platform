package zw.epay.core.service;
import org.springframework.stereotype.Service;
import zw.epay.core.repository.BeneficiaryRepository;
@Service
public class BeneficiaryService {
 private final BeneficiaryRepository repo;
 public BeneficiaryService(BeneficiaryRepository repo){this.repo=repo;}
}