package services.chat;

import models.AnswerType;

import java.util.List;

public record StructuredAiReply(
        AnswerType answerType,
        String content,
        List<Integer> citedChunkIds) {
}
