package zw.epay.core.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletBalance;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WalletBalanceConcurrencyTest {

    @Autowired
    WalletLookupRepository wallets;

    @Autowired
    WalletBalanceRepository balances;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void pessimisticWalletLockPreventsConcurrentOverspend() throws Exception {
        UUID customerA = UUID.randomUUID();
        UUID customerB = UUID.randomUUID();

        Wallet wallet = wallets.saveAndFlush(new Wallet(
                "WLT-CONC-" + UUID.randomUUID().toString().substring(0, 8),
                customerA,
                "USD"));

        WalletBalance balance = balances.saveAndFlush(new WalletBalance(wallet.getId()));
        balance.credit(new BigDecimal("100.00"));
        balances.saveAndFlush(balance);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch firstLocked = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);

        Callable<Boolean> debit = () -> new TransactionTemplate(transactionManager).execute(status -> {
            WalletBalance locked = balances.findByWalletIdForUpdate(wallet.getId())
                    .orElseThrow();
            firstLocked.countDown();

            try {
                if (!releaseFirst.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("TEST_TIMEOUT");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }

            locked.debit(new BigDecimal("75.00"));
            balances.saveAndFlush(locked);
            return true;
        });

        Future<Boolean> first = executor.submit(debit);

        assertTrue(firstLocked.await(5, TimeUnit.SECONDS));

        Future<Throwable> second = executor.submit(() -> {
            try {
                new TransactionTemplate(transactionManager).execute(status -> {
                    WalletBalance locked = balances.findByWalletIdForUpdate(wallet.getId())
                            .orElseThrow();
                    locked.debit(new BigDecimal("75.00"));
                    balances.saveAndFlush(locked);
                    return true;
                });
                return null;
            } catch (Throwable t) {
                return t;
            }
        });

        Thread.sleep(250);
        releaseFirst.countDown();

        assertTrue(first.get(5, TimeUnit.SECONDS));
        Throwable secondFailure = second.get(5, TimeUnit.SECONDS);
        assertNotNull(secondFailure);
        assertTrue(rootCause(secondFailure) instanceof IllegalStateException);
        assertEquals("INSUFFICIENT_FUNDS", rootCause(secondFailure).getMessage());

        executor.shutdownNow();

        WalletBalance finalBalance = balances.findByWalletId(wallet.getId()).orElseThrow();
        assertEquals(new BigDecimal("25.00"), finalBalance.getAvailableBalance().stripTrailingZeros());
        assertEquals(new BigDecimal("25.00"), finalBalance.getLedgerBalance().stripTrailingZeros());
    }

    private static Throwable rootCause(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
