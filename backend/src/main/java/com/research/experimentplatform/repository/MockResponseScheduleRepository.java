package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.MockResponseSchedule;
import com.research.experimentplatform.model.MockResponseScheduleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MockResponseScheduleRepository extends JpaRepository<MockResponseSchedule, Long> {

    @Query("""
            select s from MockResponseSchedule s
            where s.status = com.research.experimentplatform.model.MockResponseScheduleStatus.PENDING
              and s.scheduledAt <= :now
            order by s.scheduledAt asc
            """)
    List<MockResponseSchedule> findDue(@Param("now") LocalDateTime now);

    // Variante acotada al dueno del escenario. La usa forzar_tick_scheduler: sin este filtro un
    // TESTER que fuerza un tick inyectaria tambien las respuestas pendientes de los escenarios de
    // otros TESTERs, rompiendo el aislamiento entre bancos de pruebas.
    @Query("""
            select s from MockResponseSchedule s
            where s.status = com.research.experimentplatform.model.MockResponseScheduleStatus.PENDING
              and s.scheduledAt <= :now
              and s.testScenario.owner.id = :ownerId
            order by s.scheduledAt asc
            """)
    List<MockResponseSchedule> findDueByOwner(@Param("now") LocalDateTime now, @Param("ownerId") Long ownerId);

    List<MockResponseSchedule> findByTestScenarioIdOrderByScheduledAtAsc(Long testScenarioId);

    long countByTestScenarioIdAndStatus(Long testScenarioId, MockResponseScheduleStatus status);

    @Query("select distinct s.testScenario.id from MockResponseSchedule s where s.id in :ids")
    List<Long> findDistinctScenarioIdsByIdIn(@Param("ids") List<Long> ids);
}
