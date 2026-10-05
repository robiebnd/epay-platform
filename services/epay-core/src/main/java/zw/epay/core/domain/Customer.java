package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity @Table(name="customers",schema="epay_customer")
public class Customer {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id",nullable=false,unique=true) private UUID userId;
    @Column(name="customer_number",nullable=false,unique=true,length=32) private String customerNumber;
    @Column(name="first_name",nullable=false) private String firstName;
    @Column(name="middle_name") private String middleName;
    @Column(name="last_name",nullable=false) private String lastName;
    @Column(name="date_of_birth") private LocalDate dateOfBirth;
    @Column(length=3) private String nationality;
    @Column(name="country_of_residence",length=3) private String countryOfResidence;
    @Column(nullable=false,length=30) private String status;
    @Column(name="risk_level",nullable=false,length=30) private String riskLevel;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
    protected Customer(){}
    public Customer(UUID userId,String customerNumber,String firstName,String middleName,String lastName,String nationality,String countryOfResidence){
        this.userId=userId;this.customerNumber=customerNumber;this.firstName=firstName;this.middleName=middleName;this.lastName=lastName;this.nationality=nationality;this.countryOfResidence=countryOfResidence;this.status="ACTIVE";this.riskLevel="LOW";
    }
    @PrePersist void p(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;updatedAt=n;}
    @PreUpdate void u(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public String getCustomerNumber(){return customerNumber;} public String getFirstName(){return firstName;} public String getLastName(){return lastName;}
}