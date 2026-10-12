package zw.epay.core.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "agents", schema = "epay_cashout")
public class CashoutAgent {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;
    @Column(name = "agent_number", nullable = false, unique = true, length = 40)
    private String agentNumber;
    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;
    @Column(nullable = false, length = 20)
    private String status;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
    protected CashoutAgent() {}
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getAgentNumber() { return agentNumber; }
    public String getDisplayName() { return displayName; }
    public String getStatus() { return status; }
}
