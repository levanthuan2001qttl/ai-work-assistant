package com.aiworkassistant.task.repository;

import com.aiworkassistant.task.domain.Task;
import com.aiworkassistant.task.domain.TaskPriority;
import com.aiworkassistant.task.domain.TaskStatus;
import com.aiworkassistant.task.dto.TaskListQuery;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Nulls;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/** Tìm task với bộ lọc động, sắp xếp theo mức ưu tiên thật (không theo chuỗi) và phân trang. */
@Repository
@RequiredArgsConstructor
public class TaskSearchRepository {

    private final EntityManager entityManager;

    public Page<Task> search(UUID userId, TaskListQuery query, Instant now) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<Task> select = cb.createQuery(Task.class);
        Root<Task> task = select.from(Task.class);
        select.where(predicates(cb, task, userId, query, now)).orderBy(orders(cb, task, query));
        List<Task> items = entityManager
                .createQuery(select)
                .setFirstResult(query.page() * query.size())
                .setMaxResults(query.size())
                .getResultList();

        CriteriaQuery<Long> count = cb.createQuery(Long.class);
        Root<Task> countRoot = count.from(Task.class);
        count.select(cb.count(countRoot)).where(predicates(cb, countRoot, userId, query, now));
        long total = entityManager.createQuery(count).getSingleResult();

        return new PageImpl<>(items, PageRequest.of(query.page(), query.size()), total);
    }

    private static Predicate[] predicates(
            CriteriaBuilder cb, Root<Task> task, UUID userId, TaskListQuery query, Instant now) {
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(task.get("userId"), userId));
        predicates.add(cb.isNull(task.get("deletedAt")));
        if (!query.status().isEmpty()) {
            predicates.add(task.get("status").in(query.status()));
        }
        if (!query.priority().isEmpty()) {
            predicates.add(task.get("priority").in(query.priority()));
        }
        if (query.dueFrom() != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(task.get("dueAt"), query.dueFrom().toInstant()));
        }
        if (query.dueTo() != null) {
            predicates.add(cb.lessThan(task.get("dueAt"), query.dueTo().toInstant()));
        }
        if (Boolean.TRUE.equals(query.overdue())) {
            predicates.add(task.get("status").in(TaskStatus.OPEN));
            predicates.add(cb.lessThan(task.get("dueAt"), now));
        }
        if (query.q() != null) {
            predicates.add(cb.like(
                    cb.lower(task.get("title")), "%" + escapeLike(query.q().toLowerCase(Locale.ROOT)) + "%", '\\'));
        }
        return predicates.toArray(Predicate[]::new);
    }

    private static List<Order> orders(CriteriaBuilder cb, Root<Task> task, TaskListQuery query) {
        boolean asc = query.ascending();
        List<Order> orders = new ArrayList<>();
        switch (query.sortField()) {
            case "priority" -> orders.add(asc ? cb.asc(priorityWeight(cb, task)) : cb.desc(priorityWeight(cb, task)));
            case "createdAt" -> orders.add(asc ? cb.asc(task.get("createdAt")) : cb.desc(task.get("createdAt")));
            case "updatedAt" -> orders.add(asc ? cb.asc(task.get("updatedAt")) : cb.desc(task.get("updatedAt")));
            default -> {
                // Task không có hạn luôn xếp cuối
                Expression<Instant> dueAt = task.get("dueAt");
                orders.add(asc ? cb.asc(dueAt, Nulls.LAST) : cb.desc(dueAt, Nulls.LAST));
            }
        }
        if (!"dueAt".equals(query.sortField())) {
            orders.add(cb.asc(task.get("dueAt"), Nulls.LAST));
        }
        // Thứ tự ổn định giữa các trang (UUID v7 tăng theo thời gian tạo)
        orders.add(cb.desc(task.get("id")));
        return orders;
    }

    private static Expression<Integer> priorityWeight(CriteriaBuilder cb, Root<Task> task) {
        CriteriaBuilder.SimpleCase<TaskPriority, Integer> weight = cb.selectCase(task.get("priority"));
        for (TaskPriority priority : TaskPriority.values()) {
            weight = weight.when(priority, priority.weight());
        }
        return weight.otherwise(0);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
