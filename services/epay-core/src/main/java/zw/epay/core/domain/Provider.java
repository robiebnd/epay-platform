package zw.epay.core.domain;
import jakarta.persistence.*; import java.time.OffsetDateTime; import java.util.UUID;
@Entity @Table(name="providers",schema="epay_integration")
public class Provider {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id; @Column(name="provider_code",nullable=false,unique=true) private String providerCode; @Column(name="provider_name",nullable=false) private String providerName; @Column(name="provider_type",nullable=false) private String providerType; @Column(name="base_url") private String baseUrl; @Column(nullable=false) private String status; @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
 protected Provider(){} public Provider(String code,String name,String type,String url){providerCode=code;providerName=name;providerType=type;baseUrl=url;status="ACTIVE";} @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
 public UUID getId(){return id;} public String getProviderCode(){return providerCode;} public String getStatus(){return status;}
}