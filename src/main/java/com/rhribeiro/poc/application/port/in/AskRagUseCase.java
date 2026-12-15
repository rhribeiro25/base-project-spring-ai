package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.RagAnswer;
import com.rhribeiro.poc.domain.model.RagQuestion;

public interface AskRagUseCase {
    RagAnswer ask(RagQuestion question);
}
