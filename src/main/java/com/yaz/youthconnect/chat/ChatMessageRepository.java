package com.yaz.youthconnect.chat;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long>, JpaSpecificationExecutor<ChatMessage> {

    @Query("select m from ChatMessage m where m.chat.id = :chatId and m.role in ('user', 'assistant') order by m.createdAt asc, m.id asc")
    List<ChatMessage> conversation(@Param("chatId") Long chatId);

    @Modifying
    @Query("delete from ChatMessage m where m.chat.id = :chatId")
    void deleteByChat(@Param("chatId") Long chatId);
}
