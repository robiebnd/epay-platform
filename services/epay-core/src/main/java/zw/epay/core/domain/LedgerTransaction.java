package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="transactions",schema="epay_ledger")
public class LedgerTransaction {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="transaction_number",nullable=false,unique=true) private String transactionNumber;
    @Column(name="transaction_type",nullable=false) private String transactionType;
    @Column(name="external_reference") private String externalReference;
    @Column(nullable=false) private String status;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="completed_at") private OffsetDateTime completedAt;
    protected LedgerTransaction(){}
    public LedgerTransaction(String number,String type,String reference){transactionNumber=number;transactionType=type;externalReference=reference;status="COMPLETED";}
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);completedAt=createdAt;}
    public UUID getId(){return id;} public String getTransactionNumber(){return transactionNumber;}
}