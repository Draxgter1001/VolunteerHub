package com.taf.volunteerhub.shift;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.taf.volunteerhub.TestcontainersConfiguration;
import com.taf.volunteerhub.organization.Organization;
import com.taf.volunteerhub.organization.OrganizationRepository;
import com.taf.volunteerhub.user.User;
import com.taf.volunteerhub.user.UserRepository;

/**
 * Proves the atomic claim holds under real concurrent load against a real
 * PostgreSQL (via Testcontainers). Each thread calls claimSpot in its own
 * committed transaction, so the threads genuinely contend on the same row —
 * exactly the "20 volunteers, 1 spot" scenario.
 *
 * A start latch releases every thread simultaneously to maximise contention;
 * without it the pool would tend to serialise the calls and hide races.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ShiftConcurrencyIntegrationTest {

    @Autowired
    private ShiftRepository shiftRepository;
    @Autowired
    private OrganizationRepository organizationRepository;
    @Autowired
    private UserRepository userRepository;

    private User creator;
    private Organization org;

    @BeforeEach
    void setUp() {
        // Committed setup (no surrounding @Transactional), so the worker
        // threads can see this data.
        shiftRepository.deleteAll();
        org = organizationRepository.save(new Organization("Test Org", "test-org-" + UUID.randomUUID(), "UTC"));
        creator = userRepository.save(new User("creator-" + UUID.randomUUID() + "@x.com", "hash", "Cora", "Creator"));
    }

    private UUID publishedShiftWithCapacity(int capacity) {
        Shift shift = new Shift(
                org,
                "Saturday Food Bank",
                Instant.now().plus(2, ChronoUnit.DAYS),
                Instant.now().plus(2, ChronoUnit.DAYS).plus(4, ChronoUnit.HOURS),
                capacity,
                creator);
        shift.publish();
        return shiftRepository.save(shift).getId();
    }

    private int runClaimStorm(UUID shiftId, int threads) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();   // I'm at the start line
                go.await();          // wait for the gun
                return shiftRepository.claimSpot(shiftId);
            }));
        }

        ready.await();               // everyone is at the line
        go.countDown();              // fire
        pool.shutdown();
        assertThat(pool.awaitTermination(15, TimeUnit.SECONDS)).isTrue();

        int successes = 0;
        for (Future<Integer> f : results) {
            try {
                successes += f.get();
            } catch (Exception e) {
                throw new AssertionError("A claim thread failed unexpectedly", e);
            }
        }
        return successes;
    }

    @Test
    void onlyOneVolunteerClaimsTheLastSpot() throws InterruptedException {
        UUID shiftId = publishedShiftWithCapacity(1);

        int successes = runClaimStorm(shiftId, 20);

        assertThat(successes).isEqualTo(1);
        assertThat(shiftRepository.findById(shiftId).orElseThrow().getSpotsTaken()).isEqualTo(1);
    }

    @Test
    void capacityIsTheHardCeilingUnderContention() throws InterruptedException {
        UUID shiftId = publishedShiftWithCapacity(5);

        int successes = runClaimStorm(shiftId, 40);

        assertThat(successes).isEqualTo(5);
        assertThat(shiftRepository.findById(shiftId).orElseThrow().getSpotsTaken()).isEqualTo(5);
    }
}
