package zw.epay.core.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;
import java.util.UUID;

@Service
public class RegistrationService {
  private final UserRepository users; private final CredentialRepository credentials; private final CustomerRepository customers;
  private final KycProfileRepository kycs; private final ContactRepository contacts; private final WalletRepository wallets; private final WalletBalanceRepository balances; private final LedgerAccountRepository ledgerAccounts;
  public RegistrationService(UserRepository users,CredentialRepository credentials,CustomerRepository customers,KycProfileRepository kycs,WalletRepository wallets,WalletBalanceRepository balances,LedgerAccountRepository ledgerAccounts,ContactRepository contacts){this.users=users;this.credentials=credentials;this.customers=customers;this.kycs=kycs;this.wallets=wallets;this.balances=balances;this.ledgerAccounts=ledgerAccounts;this.contacts=contacts;}
  @Transactional public RegistrationResult register(String first,String middle,String last,String password,String nationality,String country,String phoneNumber,PasswordEncoder encoder){
    String normalizedNationality = normalizeCountryCode(nationality);\n    String normalizedCountry = normalizeCountryCode(country);\n    if(phoneNumber==null||!phoneNumber.matches("\\+?[1-9]\\d{8,14}")) throw new IllegalArgumentException("INVALID_PHONE_NUMBER");\n    String userNo="EPY-"+shortId(); IdentityUser u=users.save(new IdentityUser(userNo,"CUSTOMER","ACTIVE"));
    credentials.save(new Credential(u.getId(),"PASSWORD",encoder.encode(password),"ACTIVE"));
    if(phoneNumber==null||!phoneNumber.matches("\\+?[1-9]\\d{8,14}")) throw new IllegalArgumentException("INVALID_PHONE_NUMBER");
    Customer c=customers.save(new Customer(u.getId(),"CUS-"+shortId(),first,middle,last,nationality,country)); contacts.save(new Contact(c.getId(),"PHONE",phoneNumber,true)); kycs.save(new KycProfile(c.getId()));
    Wallet w=wallets.save(new Wallet("WAL-"+shortId(),c.getId(),"USD")); balances.save(new WalletBalance(w.getId()));
    ledgerAccounts.save(new LedgerAccount("WALACC-"+shortId(),"Customer USD wallet "+w.getWalletNumber(),"LIABILITY","CUSTOMER",c.getId(),"USD"));
    return new RegistrationResult(userNo,c.getId(),w.getWalletNumber(),"PENDING");
  }
  private String normalizeCountryCode(String value){\n    if(value==null||value.isBlank()) throw new IllegalArgumentException("INVALID_COUNTRY");\n    String v=value.trim().toUpperCase(java.util.Locale.ROOT);\n    if(v.length()==3) return v;\n    return switch(v){\n      case "ZIMBABWE", "ZIMBABWEAN" -> "ZWE";\n      case "ZAMBIA", "ZAMBIAN" -> "ZMB";\n      case "BOTSWANA", "MOTSWANA" -> "BWA";\n      case "SOUTH AFRICA", "SOUTH AFRICAN" -> "ZAF";\n      case "MOZAMBIQUE", "MOZAMBICAN" -> "MOZ";\n      case "MALAWI", "MALAWIAN" -> "MWI";\n      case "UNITED KINGDOM", "BRITISH" -> "GBR";\n      case "UNITED STATES", "UNITED STATES OF AMERICA", "AMERICAN" -> "USA";\n      default -> throw new IllegalArgumentException("INVALID_COUNTRY_CODE");\n    };\n  }\n  private String shortId(){return UUID.randomUUID().toString().replace("-","").substring(0,12).toUpperCase();}
  public record RegistrationResult(String userNumber,UUID customerId,String walletNumber,String kycStatus){}
}
