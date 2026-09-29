package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="contacts", schema="epay_customer")
public class Contact {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="customer_id",nullable=false) private UUID customerId;
    @Column(name="contact_type",nullable=false,length=30) private String contactType;
    @Column(name="contact_value",nullable=false,length=255) private String contactValue;
    @Column(nullable=false) private boolean verified;
    @Column(name="primary_contact",nullable=false) private boolean primaryContact;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
    protected Contact(){}
    public Contact(UUID customerId,String type,String value,boolean primary){this.customerId=customerId;this.contactType=type;this.contactValue=value;this.verified=false;this.primaryContact=primary;}
    @PrePersist void pre(){var n=OffsetDateTime.now(java.time.ZoneOffset.UTC);createdAt=n;updatedAt=n;}
    @PreUpdate void update(){updatedAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getId(){return id;} public UUID getCustomerId(){return customerId;} public String getContactValue(){return contactValue;}
    public void verify(){verified=true;} public boolean isVerified(){return verified;}
}
