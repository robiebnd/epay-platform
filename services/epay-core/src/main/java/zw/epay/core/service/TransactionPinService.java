package zw.epay.core.service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.Credential;
import zw.epay.core.repository.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class TransactionPinService {
 private final UserRepository users; private final CredentialRepository credentials; private final PasswordEncoder encoder;
 public TransactionPinService(UserRepository users,CredentialRepository credentials,PasswordEncoder encoder){this.users=users;this.credentials=credentials;this.encoder=encoder;}
 @Transactional public void set(UUID userId,String pin){
  validate(pin); var u=users.findById(userId).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
  if(credentials.findByUserIdAndCredentialType(userId,"TRANSACTION_PIN").isPresent())throw new IllegalStateException("TRANSACTION_PIN_ALREADY_SET");
  credentials.save(new Credential(userId,"TRANSACTION_PIN",encoder.encode(pin),"ACTIVE"));
 }
 /**
  * Verifies a transaction PIN on the caller's connection and transaction.
  *
  * <p>A rejection throws {@link TransactionPinRejectedException}. This method and every money-moving
  * caller declare noRollbackFor that exception, so the failed-attempt counter commits and the lockout
  * actually triggers. (Rolling it back with the payment allowed unlimited guessing.) A separate
  * REQUIRES_NEW transaction is deliberately not used: it needs a second pooled connection while the
  * caller holds one, which can exhaust the pool under load. The user row is locked so concurrent
  * guesses cannot overwrite each other's count. Callers must verify before writing anything else.
  */
 @Transactional(noRollbackFor = TransactionPinRejectedException.class)
 public void verify(UUID userId,String pin){
  var u=users.findByIdForUpdate(userId).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
  if(u.transactionPinLocked())throw new TransactionPinRejectedException("TRANSACTION_PIN_LOCKED");
  var c=credentials.findByUserIdAndCredentialType(userId,"TRANSACTION_PIN").orElseThrow(()->new TransactionPinRejectedException("TRANSACTION_PIN_REQUIRED"));
  if(pin==null||!encoder.matches(pin,c.getCredentialHash())){u.failedTransactionPin();users.save(u);throw new TransactionPinRejectedException(u.transactionPinLocked()?"TRANSACTION_PIN_LOCKED":"INVALID_TRANSACTION_PIN");}
  u.successfulTransactionPin();users.save(u);
 }
 private void validate(String pin){if(pin==null||!pin.matches("\\d{4,6}"))throw new IllegalArgumentException("TRANSACTION_PIN_MUST_BE_4_TO_6_DIGITS");}
}
