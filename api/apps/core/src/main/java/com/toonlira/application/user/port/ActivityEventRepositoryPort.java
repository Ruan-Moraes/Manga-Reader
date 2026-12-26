package com.toonlira.application.user.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import com.toonlira.domain.user.entity.ActivityEvent;

/**
 * Port de saída — acesso a dados do feed de atividades (MongoDB).
 */
public interface ActivityEventRepositoryPort {
    ActivityEvent save(ActivityEvent event);

    Page<ActivityEvent> findVisibleByUserId(String userId, Pageable pageable);

    List<ActivityEvent> findAllByUserId(String userId);

    Slice<ActivityEvent> sliceByUserId(String userId, Pageable pageable);

    /**
     * Marca um evento como oculto, desde que pertença ao usuário informado.
     *
     * @return {@code true} se algum documento foi alterado (evento existe e é do usuário)
     */
    boolean hide(String eventId, String userId);

    void deleteAllByUserId(String userId);
}
