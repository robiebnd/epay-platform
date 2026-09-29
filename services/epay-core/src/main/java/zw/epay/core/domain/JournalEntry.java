package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="journal_entries",schema="epay_ledger")
public class JournalEntry {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="journal_number",nullable=false,unique=true) private String journalNumber;
    @Column(name="transaction_id",nullable=false) private UUID transactionId;
    @Column(name="reference") private String reference;
    @Column(name="description") private String description;
    @Column(nullable=false) private String status;
    @Column(name="entry_type",nullable=false) private String entryType;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="posted_at") private OffsetDateTime postedAt;
    protected JournalEntry(){}
    public JournalEntry(String number,UUID tx,String reference,String description,String type){this.journalNumber=number;this.transactionId=tx;this.reference=reference;this.description=description;this.entryType=type;this.status="POSTED";}
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);postedAt=createdAt;}
    public UUID getId(){return id;}
}