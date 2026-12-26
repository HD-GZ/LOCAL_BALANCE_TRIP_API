package live.lbtrip.domain.incentive.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;

import live.lbtrip.domain.incentive.model.Incentive;
import live.lbtrip.domain.incentive.model.IncentiveRegion;
import live.lbtrip.domain.region.model.RegionCandidate;

@DataJpaTest
class IncentiveActiveQueryTest {

    @Autowired
    private IncentiveRepository incentiveRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 진행중이거나_상시인_인센티브만_마감일_오름차순으로_조회한다() {
        LocalDate today = LocalDate.now();
        RegionCandidate candidate = RegionCandidate.create("전라남도 담양군", "46", "710");
        entityManager.persist(candidate);

        Incentive active = incentive(candidate, "진행중 인센티브",
            today.minusDays(5), today.plusDays(10));
        Incentive alwaysOn = incentive(candidate, "상시 인센티브",
            today.minusDays(1), null);
        Incentive expired = incentive(candidate, "종료된 인센티브",
            today.minusDays(20), today.minusDays(1));
        Incentive future = incentive(candidate, "예정된 인센티브",
            today.plusDays(5), today.plusDays(20));

        incentiveRepository.save(active);
        incentiveRepository.save(alwaysOn);
        incentiveRepository.save(expired);
        incentiveRepository.save(future);
        entityManager.flush();
        entityManager.clear();

        List<Incentive> result = incentiveRepository.findActiveByRegion(candidate.getId(), today);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(Incentive::getTitle)
            .containsExactly("진행중 인센티브", "상시 인센티브");
    }

    @Test
    void 지역_한정_혜택의_가장_빠른_마감일로_지역을_정렬하고_만료_다음날_제외한다() {
        LocalDate lastDay = LocalDate.of(2026, 12, 31);
        RegionCandidate gangjin = persistRegion("강진군", "46", "810");
        RegionCandidate jecheon = persistRegion("제천시", "43", "150");
        RegionCandidate pyeongchang = persistRegion("평창군", "51", "760");
        RegionCandidate hwacheon = persistRegion("화천군", "51", "790");
        RegionCandidate other = persistRegion("담양군", "46", "710");
        LocalDate start = lastDay.minusDays(5);

        Incentive shared = incentive(other, "여러 지역 공통 혜택", start, lastDay);
        shared.replaceRegions(List.of(IncentiveRegion.create(other), IncentiveRegion.create(jecheon)));
        incentiveRepository.saveAll(List.of(
            shared,
            incentive(gangjin, "강진 반값여행", start, lastDay.plusDays(3)),
            incentive(gangjin, "강진 상시 혜택", start, null),
            incentive(jecheon, "제천 무료입장", start, null),
            incentive(pyeongchang, "평창 케이블카 할인", start, null),
            incentive(hwacheon, "화천 반값여행", start, lastDay),
            incentive(other, "예정된 담양 혜택", lastDay.plusDays(2), null)));
        entityManager.flush();
        entityManager.clear();

        assertThat(incentiveRepository.findRegionsWithActiveSingleRegionIncentives(lastDay, PageRequest.of(0, 6)))
            .extracting(RegionCandidate::getId)
            .containsExactly(hwacheon.getId(), gangjin.getId(), jecheon.getId(), pyeongchang.getId());
        assertThat(incentiveRepository.findRegionsWithActiveSingleRegionIncentives(lastDay.plusDays(1), PageRequest.of(0, 6)))
            .extracting(RegionCandidate::getId)
            .containsExactly(gangjin.getId(), jecheon.getId(), pyeongchang.getId());
        assertThat(incentiveRepository.findRegionsWithActiveSingleRegionIncentives(lastDay, PageRequest.of(0, 2)))
            .extracting(RegionCandidate::getId)
            .containsExactly(hwacheon.getId(), gangjin.getId());
    }

    private RegionCandidate persistRegion(String name, String regionCode, String districtCode) {
        RegionCandidate candidate = RegionCandidate.create(name, regionCode, districtCode);
        entityManager.persist(candidate);
        return candidate;
    }

    private Incentive incentive(RegionCandidate candidate, String title, LocalDate startDate, LocalDate endDate) {
        Incentive incentive = Incentive.create(title, "https://event.example.com", "설명", startDate, endDate);
        incentive.replaceRegions(List.of(IncentiveRegion.create(candidate)));
        return incentive;
    }
}
