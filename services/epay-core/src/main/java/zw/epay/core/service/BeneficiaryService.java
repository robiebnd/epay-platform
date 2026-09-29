package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.BeneficiaryCreateRequest;
import zw.epay.core.api.BeneficiaryResponse;
import zw.epay.core.domain.Beneficiary;
import zw.epay.core.repository.BeneficiaryRepository;
import zw.epay.core.repository.WalletLookupRepository;

import java.util.List;
import java.util.UUID;

@Service
public class BeneficiaryService {
    private final BeneficiaryRepository repo;
    private final WalletLookupRepository wallets;

    public BeneficiaryService(BeneficiaryRepository repo, WalletLookupRepository wallets) {
        this.repo = repo;
        this.wallets = wallets;
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> list(UUID customerId) {
        return repo.findByCustomerIdAndStatusOrderByNicknameAsc(customerId, "ACTIVE").stream()
            .map(this::response)
            .toList();
    }

    @Transactional
    public BeneficiaryResponse add(UUID customerId, BeneficiaryCreateRequest q) {
        if (q == null || q.walletNumber() == null || q.walletNumber().isBlank()) {
            throw new IllegalArgumentException("WALLET_NUMBER_REQUIRED");
        }
        if (q.nickname() == null || q.nickname().isBlank()) {
            throw new IllegalArgumentException("NICKNAME_REQUIRED");
        }

        String walletNumber = q.walletNumber().trim();
        String nickname = q.nickname().trim();

        if (walletNumber.length() > 40) {
            throw new IllegalArgumentException("WALLET_NUMBER_TOO_LONG");
        }
        if (nickname.length() > 80) {
            throw new IllegalArgumentException("NICKNAME_TOO_LONG");
        }

        var wallet = wallets.findByWalletNumber(walletNumber)
            .orElseThrow(() -> new IllegalArgumentException("WALLET_NOT_FOUND"));

        if (wallet.getOwnerId().equals(customerId)) {
            throw new IllegalArgumentException("SELF_BENEFICIARY_NOT_ALLOWED");
        }
        if (!"USD".equals(wallet.getCurrencyCode())) {
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        }
        if (repo.existsByCustomerIdAndWalletNumber(customerId, wallet.getWalletNumber())) {
            throw new IllegalArgumentException("BENEFICIARY_EXISTS");
        }

        return response(repo.save(new Beneficiary(customerId, wallet.getWalletNumber(), nickname)));
    }

    @Transactional
    public BeneficiaryResponse deactivate(UUID customerId, UUID beneficiaryId) {
        var beneficiary = repo.findByIdAndCustomerId(beneficiaryId, customerId)
            .orElseThrow(() -> new IllegalArgumentException("BENEFICIARY_NOT_FOUND"));

        if (!"ACTIVE".equals(beneficiary.getStatus())) {
            throw new IllegalArgumentException("BENEFICIARY_NOT_ACTIVE");
        }

        beneficiary.deactivate();
        return response(beneficiary);
    }

    private BeneficiaryResponse response(Beneficiary b) {
        return new BeneficiaryResponse(
            b.getId().toString(),
            b.getWalletNumber(),
            b.getNickname(),
            b.getStatus()
        );
    }
}
