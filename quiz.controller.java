package com.example.quiz.controller;

import com.example.quiz.model.Question;
import com.example.quiz.model.Quiz;
import com.example.quiz.model.Submission;
import com.example.quiz.repo.QuizRepository;
import com.example.quiz.repo.SubmissionRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/quiz")
public class QuizController {

    private final QuizRepository quizRepo;
    private final SubmissionRepository submissionRepo;

    public QuizController(QuizRepository quizRepo, SubmissionRepository submissionRepo) {
        this.quizRepo = quizRepo;
        this.submissionRepo = submissionRepo;
    }

    @GetMapping("/{id}/start")
    public String startQuiz(@PathVariable Long id, Model model, HttpSession session) {
        Optional<Quiz> quizOpt = quizRepo.findById(id);
        if (quizOpt.isEmpty()) {
            return "redirect:/";
        }
        Quiz quiz = quizOpt.get();

        String key = "quizStart_" + id;
        Instant now = Instant.now();
        if (session.getAttribute(key) == null) {
            session.setAttribute(key, now);
        }
        Instant startedAt = (Instant) session.getAttribute(key);
        long elapsed = Duration.between(startedAt, now).getSeconds();
        long remaining = Math.max(0, quiz.getDurationSeconds() - elapsed);

        model.addAttribute("quiz", quiz);
        model.addAttribute("remaining", remaining);
        return "quiz";
    }

    @PostMapping("/{id}/submit")
    public String submitQuiz(@PathVariable Long id,
                             @RequestParam Map<String,String> params,
                             HttpSession session,
                             Authentication auth,
                             Model model) {

        Optional<Quiz> quizOpt = quizRepo.findById(id);
        if (quizOpt.isEmpty()) return "redirect:/";

        Quiz quiz = quizOpt.get();

        String key = "quizStart_" + id;
        Instant startedAt = (Instant) session.getAttribute(key);
        if (startedAt == null) startedAt = Instant.now();

        int score = 0;
        List<Question> qs = quiz.getQuestions();
        for (Question q : qs) {
            String field = "q_" + q.getId();
            String picked = params.getOrDefault(field, "");
            if (picked.equalsIgnoreCase(q.getCorrectOption())) {
                score++;
            }
        }

        Submission sub = Submission.builder()
                .quiz(quiz)
                .username(auth != null ? auth.getName() : "anonymous")
                .startedAt(startedAt)
                .submittedAt(Instant.now())
                .score(score)
                .total(qs.size())
                .build();
        submissionRepo.save(sub);

        session.removeAttribute(key);

        model.addAttribute("quiz", quiz);
        model.addAttribute("score", score);
        model.addAttribute("total", qs.size());
        return "result";
    }
}
