package com.dogfriends.chat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chats/{matchId}/messages")
class ChatController {
    record SendRequest(@NotBlank @Size(max = 2000) String text) {
    }

    record Message(long id, UUID senderId, String text, OffsetDateTime sentAt) {
    }

    private final JdbcClient db;
    private final MatchClient matches;

    ChatController(JdbcClient db, MatchClient matches) {
        this.db = db;
        this.matches = matches;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Message send(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID matchId,
                 @Valid @RequestBody SendRequest request) {
        matches.requireMember(matchId, jwt.getTokenValue());
        return db.sql("""
                insert into chat.message (match_id, sender_id, body)
                values (:match, :sender, :body)
                returning id, sender_id, body, sent_at""")
                .param("match", matchId)
                .param("sender", UUID.fromString(jwt.getSubject()))
                .param("body", request.text())
                .query((rs, row) -> new Message(rs.getLong("id"), rs.getObject("sender_id", UUID.class),
                        rs.getString("body"), rs.getObject("sent_at", OffsetDateTime.class)))
                .single();
    }

    /** Oldest first. For new messages pass the last received id as afterId. */
    @GetMapping
    List<Message> history(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID matchId,
                          @RequestParam(defaultValue = "0") long afterId,
                          @RequestParam(defaultValue = "50") int limit) {
        matches.requireMember(matchId, jwt.getTokenValue());
        return db.sql("""
                select id, sender_id, body, sent_at from chat.message
                where match_id = :match and id > :after
                order by id limit :limit""")
                .param("match", matchId).param("after", afterId).param("limit", Math.clamp(limit, 1, 100))
                .query((rs, row) -> new Message(rs.getLong("id"), rs.getObject("sender_id", UUID.class),
                        rs.getString("body"), rs.getObject("sent_at", OffsetDateTime.class)))
                .list();
    }
}
