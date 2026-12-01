package com.ctms.domain.report.repository;

import com.ctms.domain.report.entity.ReportActionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public interface ReportActionItemRepository extends JpaRepository<ReportActionItem, Long> {
    List<ReportActionItem> findByReportIdOrderByOrderIndex(Long reportId);
    void deleteByReportId(Long reportId);

    /** [sourceItemId, 그 트래커 항목이 처음 실린 리포트 id] */
    @Query("SELECT i.sourceItem.id, MIN(i.report.id) FROM ReportActionItem i "
         + "WHERE i.sourceItem.id IN :sourceIds GROUP BY i.sourceItem.id")
    List<Object[]> findFirstReportIdRows(@Param("sourceIds") Collection<Long> sourceIds);

    /**
     * 트래커 항목별로 처음 실린 리포트 : New / Ongoing 표시용
     * 이 리포트보다 앞선 리포트에 실린 적이 있으면 Ongoing, 없으면 New (리포트 id 순 = 만든 순서)
     */
    default Map<Long, Long> findFirstReportIds(Collection<Long> sourceIds) {
        List<Long> ids = sourceIds.stream().filter(Objects::nonNull).distinct().toList();
        Map<Long, Long> result = new HashMap<>();
        if (ids.isEmpty()) return result;
        findFirstReportIdRows(ids).forEach(r -> result.put((Long) r[0], (Long) r[1]));
        return result;
    }
}
