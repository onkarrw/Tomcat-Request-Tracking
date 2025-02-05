package com.analytics.repository;

import com.analytics.model.Event;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Builds {@link Specification} for filtered recent-event queries. */
public final class EventSearchSpecifications {

	private EventSearchSpecifications() {}

	public static Specification<Event> recentFiltered(
			String eventType,
			Instant from,
			Instant to,
			Integer httpStatus,
			String statusOp,
			Long minDurationMs,
			String searchAny) {
		return (root, query, cb) -> {
			List<Predicate> ands = new ArrayList<>();

			if (eventType != null && !eventType.isBlank()) {
				ands.add(cb.equal(root.get("eventType"), eventType.trim()));
			}
			if (from != null) {
				ands.add(cb.greaterThanOrEqualTo(root.get("timestamp"), from));
			}
			if (to != null) {
				ands.add(cb.lessThanOrEqualTo(root.get("timestamp"), to));
			}
			if (httpStatus != null) {
				boolean notEq = "ne".equalsIgnoreCase(statusOp);
				if (notEq) {
					ands.add(
							cb.or(cb.isNull(root.get("httpStatus")), cb.notEqual(root.get("httpStatus"), httpStatus)));
				} else {
					ands.add(cb.equal(root.get("httpStatus"), httpStatus));
				}
			}
			if (minDurationMs != null) {
				ands.add(cb.isNotNull(root.get("httpDurationMs")));
				ands.add(cb.gt(root.get("httpDurationMs"), minDurationMs));
			}
			if (searchAny != null && !searchAny.isBlank()) {
				ands.add(globalSearchPredicate(root, cb, searchAny.trim()));
			}

			if (ands.isEmpty()) {
				return cb.conjunction();
			}
			return cb.and(ands.toArray(Predicate[]::new));
		};
	}

	private static Predicate globalSearchPredicate(
			jakarta.persistence.criteria.Root<Event> root,
			jakarta.persistence.criteria.CriteriaBuilder cb,
			String raw) {
		char esc = '\\';
		String term = raw.toLowerCase();
		String p = "%" + escapeLike(term) + "%";
		List<Predicate> ors = new ArrayList<>();
		ors.add(cb.like(cb.lower(root.get("eventType")), p, esc));
		ors.add(cb.like(cb.lower(root.get("userId")), p, esc));
		ors.add(cb.like(cb.lower(cb.coalesce(root.get("httpMethod"), cb.literal(""))), p, esc));
		ors.add(cb.like(cb.lower(cb.coalesce(root.get("httpRequestUri"), cb.literal(""))), p, esc));
		ors.add(cb.like(cb.lower(cb.coalesce(root.get("httpQueryString"), cb.literal(""))), p, esc));
		ors.add(cb.like(cb.lower(cb.coalesce(root.get("httpContextPath"), cb.literal(""))), p, esc));
		ors.add(cb.like(cb.lower(cb.coalesce(root.get("httpRemoteAddr"), cb.literal(""))), p, esc));

		try {
			UUID u = UUID.fromString(raw);
			ors.add(cb.equal(root.get("id"), u));
		} catch (IllegalArgumentException ignored) {
			// not a UUID
		}
		try {
			int st = Integer.parseInt(raw);
			ors.add(cb.equal(root.get("httpStatus"), st));
		} catch (NumberFormatException ignored) {
			// not an int
		}
		try {
			long ms = Long.parseLong(raw);
			ors.add(cb.equal(root.get("httpDurationMs"), ms));
		} catch (NumberFormatException ignored) {
			// not a long
		}

		return cb.or(ors.toArray(Predicate[]::new));
	}

	private static String escapeLike(String s) {
		return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
