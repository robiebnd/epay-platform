package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="journal_lines",schema="epay_ledger")
public class JournalLine {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="journal_entry_id",nullable=false) private UUID journalEntryId;
    @Column(name="ledger_account_id",nullable=false) private UUID ledgerAccountId;
    @Column(nullable=false) private String direction;
    @Column(nullable=false,precision=20,scale=6) private BigDecimal amount;
    @Column(name="currency_code",nullable=false,length=3) private String currencyCode;
    @Column(name="line_reference") private String lineReference;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    protected JournalLine(){}
    public JournalLine(UUID journalEntryId,UUID ledgerAccountId,String direction,BigDecimal amount,String currencyCode,String ref){
        this.journalEntryId=journalEntryId;this.ledgerAccountId=ledgerAccountId;this.direction=direction;this.amount=amount;this.currencyCode=currencyCode;this.lineReference=ref;
    }
    @PrePersist void p(){createdAt=OffsetDateTime.now(java.time.ZoneOffset.UTC);}
    public UUID getLedgerAccountId(){return ledgerAccountId;} public String getCurrencyCode(){return currencyCode;} public BigDecimal getAmount(){return amount;} public String getDirection(){return direction;} public UUID getJournalEntryId(){return journalEntryId;}
}