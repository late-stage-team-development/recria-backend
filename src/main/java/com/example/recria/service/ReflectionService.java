package com.example.recria.service;

import com.example.recria.dto.ReflectionRequest;
import com.example.recria.dto.ReflectionResponse;
import com.example.recria.entity.Company;
import com.example.recria.entity.Event;
import com.example.recria.entity.Reflection;
import com.example.recria.entity.User;
import com.example.recria.repository.CompanyRepository;
import com.example.recria.repository.EventRepository;
import com.example.recria.repository.ReflectionRepository;
import com.example.recria.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

/** 面接振り返りの取得・新規作成・更新を担当するService。 */
@Service
public class ReflectionService {

    private final CompanyRepository companyRepository;
    private final EventRepository eventRepository;
    private final ReflectionRepository reflectionRepository;
    private final UserRepository userRepository;

    public ReflectionService(
            CompanyRepository companyRepository,
            EventRepository eventRepository,
            ReflectionRepository reflectionRepository,
            UserRepository userRepository) {
        this.companyRepository = companyRepository;
        this.eventRepository = eventRepository;
        this.reflectionRepository = reflectionRepository;
        this.userRepository = userRepository;
    }

    /** 振り返りを取得する。未記入の場合は入力画面用の空データを返す。 */
    public ReflectionResponse find(String email, Long companyId, Long eventId) {
        Event event = requireAccessibleEvent(email, companyId, eventId);
        Optional<Reflection> reflection = reflectionRepository.findByEventId(eventId);
        return toResponse(event, reflection.orElse(null));
    }

    /** 振り返りを新規登録、または既存データを更新する。 */
    @Transactional
    public ReflectionResponse upsert(
            String email, Long companyId, Long eventId, ReflectionRequest request) {
        Event event = requireAccessibleEvent(email, companyId, eventId);
        Optional<Reflection> existing = reflectionRepository.findByEventId(eventId);

        Reflection reflection = existing.orElseGet(Reflection::new);
        reflection.setEventId(eventId);
        reflection.setReflectionText(request.getReflectionText().trim());

        if (existing.isPresent()) {
            if (reflectionRepository.update(reflection) == 0) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "振り返りを更新できませんでした");
            }
        } else {
            if (reflectionRepository.create(reflection) == 0) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "振り返りを登録できませんでした");
            }
        }

        // 合否はeventsテーブルで管理する設計のため、値が指定された場合だけ同じトランザクションで更新する。
        // resultが省略された場合は既存の合否を維持する。
        if (request.getResult() != null
                && eventRepository.updateResult(eventId, companyId, request.getResult()) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "予定情報が見つかりません");
        }

        Event updatedEvent = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "予定情報が見つかりません"));
        Reflection updatedReflection = reflectionRepository.findByEventId(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "保存した振り返りを取得できませんでした"));
        return toResponse(updatedEvent, updatedReflection);
    }

    /** 予定→企業→ユーザーの順にたどり、ログインユーザー本人のデータか確認する。 */
    private Event requireAccessibleEvent(String email, Long companyId, Long eventId) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ログインしてください");
        }
        Long userId = userRepository.findByEmail(email)
                .map(User::getUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "ログインしてください"));
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "企業情報が見つかりません"));
        if (!userId.equals(company.getUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "企業情報が見つかりません");
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "予定情報が見つかりません"));
        if (!companyId.equals(event.getCompanyId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "予定情報が見つかりません");
        }
        return event;
    }

    private ReflectionResponse toResponse(Event event, Reflection reflection) {
        ReflectionResponse response = new ReflectionResponse();
        response.setEventId(event.getEventId());
        response.setReflectionText(reflection == null ? "" : reflection.getReflectionText());
        response.setResult(event.getResult());
        response.setUpdatedAt(reflection == null ? null : reflection.getUpdatedAt());
        return response;
    }
}
