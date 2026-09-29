package zw.epay.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
import zw.epay.core.domain.Contact;

public interface ContactRepository extends JpaRepository<Contact,UUID>{
    Optional<Contact> findByContactTypeAndContactValue(String contactType,String contactValue);
    Optional<Contact> findByCustomerIdAndContactType(UUID customerId,String contactType);
}
