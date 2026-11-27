package com.yaz.youthconnect.courses;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yaz.youthconnect.ai.QuizGenerationService;
import com.yaz.youthconnect.users.User;

/**
 * Question selection for course and module quizzes: unseen questions only,
 * generated with OpenAI when fewer than needed are left, history cleared
 * after 200 seen questions (UserQuizQuestionHistory.clear_history_if_needed).
 */
@Service
public class CourseQuizService {

    public static final int COURSE_QUESTIONS = 15;
    public static final int MODULE_QUESTIONS = 10;
    private static final int HISTORY_LIMIT = 200;

    /** Raised when questions could not be generated or are still too few. */
    public static class GenerationFailed extends RuntimeException {
        public GenerationFailed() {
            super("Failed to generate questions. Please try again later.");
        }
    }

    private final EntityManager em;
    private final UserQuizQuestionHistoryRepository history;
    private final QuizGenerationService generator;

    public CourseQuizService(EntityManager em, UserQuizQuestionHistoryRepository history,
                             QuizGenerationService generator) {
        this.em = em;
        this.history = history;
        this.generator = generator;
    }

    @Transactional
    public List<CourseQuizQuestion> courseQuestions(User user, Course course) {
        List<Long> seen = history.seenCourseQuestionIds(user.getId(), course.getId());
        if (seen.size() >= HISTORY_LIMIT) {
            history.deleteCourseHistory(user.getId(), course.getId());
            seen = List.of();
        }
        if (countUnseen("CourseQuizQuestion", "course", course.getId(), seen) < COURSE_QUESTIONS) {
            try {
                generator.generateCourseQuestions(course, COURSE_QUESTIONS);
            } catch (Exception e) {
                throw new GenerationFailed();
            }
            em.flush();
            em.clear();
        }
        long total = countUnseen("CourseQuizQuestion", "course", course.getId(), seen);
        if (total < COURSE_QUESTIONS) {
            throw new GenerationFailed();
        }
        List<CourseQuizQuestion> selected = pick(CourseQuizQuestion.class, "CourseQuizQuestion", "course",
                course.getId(), seen, total, COURSE_QUESTIONS);
        User managedUser = em.getReference(User.class, user.getId());
        for (CourseQuizQuestion q : selected) {
            if (!history.existsByUserIdAndCourseQuestionId(user.getId(), q.getId())) {
                UserQuizQuestionHistory h = new UserQuizQuestionHistory();
                h.setUser(managedUser);
                h.setCourseQuestion(q);
                history.save(h);
            }
        }
        return selected;
    }

    @Transactional
    public List<ModuleQuizQuestion> moduleQuestions(User user, CourseModule module) {
        List<Long> seen = history.seenModuleQuestionIds(user.getId(), module.getId());
        if (seen.size() >= HISTORY_LIMIT) {
            history.deleteModuleHistory(user.getId(), module.getId());
            seen = List.of();
        }
        if (countUnseen("ModuleQuizQuestion", "module", module.getId(), seen) < MODULE_QUESTIONS) {
            try {
                generator.generateModuleQuestions(module, MODULE_QUESTIONS);
            } catch (Exception e) {
                throw new GenerationFailed();
            }
            em.flush();
            em.clear();
        }
        long total = countUnseen("ModuleQuizQuestion", "module", module.getId(), seen);
        if (total < MODULE_QUESTIONS) {
            throw new GenerationFailed();
        }
        List<ModuleQuizQuestion> selected = pick(ModuleQuizQuestion.class, "ModuleQuizQuestion", "module",
                module.getId(), seen, total, MODULE_QUESTIONS);
        User managedUser = em.getReference(User.class, user.getId());
        for (ModuleQuizQuestion q : selected) {
            if (!history.existsByUserIdAndModuleQuestionId(user.getId(), q.getId())) {
                UserQuizQuestionHistory h = new UserQuizQuestionHistory();
                h.setUser(managedUser);
                h.setModuleQuestion(q);
                history.save(h);
            }
        }
        return selected;
    }

    private String where(String parent, List<Long> seen) {
        return " where q." + parent + ".id = :parent and q.isActive = true"
                + (seen.isEmpty() ? "" : " and q.id not in :seen");
    }

    private long countUnseen(String entity, String parent, Long parentId, List<Long> seen) {
        TypedQuery<Long> query = em.createQuery("select count(q) from " + entity + " q" + where(parent, seen), Long.class)
                .setParameter("parent", parentId);
        if (!seen.isEmpty()) {
            query.setParameter("seen", seen);
        }
        return query.getSingleResult();
    }

    /** A random window of {@code n} questions in Meta order (-created_at), like [offset:offset+n]. */
    private <Q> List<Q> pick(Class<Q> type, String entity, String parent, Long parentId, List<Long> seen,
                             long total, int n) {
        long maxOffset = total - n;
        int offset = maxOffset > 0 ? (int) ThreadLocalRandom.current().nextLong(maxOffset + 1) : 0;
        TypedQuery<Q> query = em.createQuery("select q from " + entity + " q" + where(parent, seen)
                        + " order by q.createdAt desc, q.id desc", type)
                .setParameter("parent", parentId)
                .setFirstResult(offset)
                .setMaxResults(n);
        if (!seen.isEmpty()) {
            query.setParameter("seen", seen);
        }
        return query.getResultList();
    }
}
