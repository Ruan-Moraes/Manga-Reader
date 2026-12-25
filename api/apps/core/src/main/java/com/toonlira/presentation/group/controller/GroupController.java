package com.toonlira.presentation.group.controller;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.toonlira.shared.web.CurrentUserId;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.toonlira.application.group.usecase.AddWorkToGroupUseCase;
import com.toonlira.application.group.usecase.CreateGroupUseCase;
import com.toonlira.application.group.usecase.GetGroupByIdUseCase;
import com.toonlira.application.group.usecase.GetGroupByUsernameUseCase;
import com.toonlira.application.group.usecase.GetGroupMemberDetailUseCase;
import com.toonlira.application.group.usecase.GetGroupsByTitleIdUseCase;
import com.toonlira.application.group.usecase.GetGroupsUseCase;
import com.toonlira.application.group.usecase.GetGroupWorksUseCase;
import com.toonlira.application.group.usecase.JoinGroupUseCase;
import com.toonlira.application.group.usecase.LeaveGroupUseCase;
import com.toonlira.application.group.usecase.RemoveWorkFromGroupUseCase;
import com.toonlira.application.group.usecase.SupportGroupUseCase;
import com.toonlira.application.group.usecase.UnsupportGroupUseCase;
import com.toonlira.application.group.usecase.UpdateGroupUseCase;
import com.toonlira.domain.group.valueobject.GroupRole;
import com.toonlira.presentation.group.dto.AddWorkRequest;
import com.toonlira.presentation.group.dto.CreateGroupRequest;
import com.toonlira.presentation.group.dto.GroupMemberDetailResponse;
import com.toonlira.presentation.group.dto.GroupPreviewResponse;
import com.toonlira.presentation.group.dto.GroupResponse;
import com.toonlira.presentation.group.dto.UpdateGroupRequest;
import com.toonlira.presentation.group.mapper.GroupMapper;
import com.toonlira.presentation.search.dto.RelatedTitleResponse;
import com.toonlira.presentation.search.mapper.RelatedTitleMapper;
import com.toonlira.shared.dto.ApiResponse;
import com.toonlira.shared.dto.PageResponse;
import com.toonlira.shared.web.PageParams;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Controller de grupos de tradução.
 * <p>
 * GET é público; POST (criar/entrar) requer autenticação.
 */
@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
@Tag(name = "Groups", description = "Grupos de tradução / scanlation")
public class GroupController {
    private final GetGroupsUseCase getGroupsUseCase;
    private final GetGroupWorksUseCase getGroupWorksUseCase;
    private final GetGroupByIdUseCase getGroupByIdUseCase;
    private final GetGroupByUsernameUseCase getGroupByUsernameUseCase;
    private final GetGroupMemberDetailUseCase getGroupMemberDetailUseCase;
    private final GetGroupsByTitleIdUseCase getGroupsByTitleIdUseCase;
    private final CreateGroupUseCase createGroupUseCase;
    private final UpdateGroupUseCase updateGroupUseCase;
    private final JoinGroupUseCase joinGroupUseCase;
    private final LeaveGroupUseCase leaveGroupUseCase;
    private final AddWorkToGroupUseCase addWorkToGroupUseCase;
    private final RemoveWorkFromGroupUseCase removeWorkFromGroupUseCase;
    private final SupportGroupUseCase supportGroupUseCase;
    private final UnsupportGroupUseCase unsupportGroupUseCase;
    private final GroupMapper groupMapper;

    @GetMapping
    @Operation(summary = "Listar grupos", description = "Retorna grupos de tradução com paginação")
    public ResponseEntity<ApiResponse<PageResponse<GroupResponse>>> getAll(
            @RequestParam(required = false) String search,
            @PageParams(defaultSort = "id", defaultDirection = "asc",
                    allow = {"id", "platformJoinedAt", "totalTitles",
                            "rating", "popularity"})
            Pageable pageable
    ) {
        var result = search == null || search.isBlank()
                ? getGroupsUseCase.execute(pageable)
                : getGroupsUseCase.execute(search, pageable);

        var mapped = result.map(groupMapper::toResponse);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapped)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar grupo por ID", description = "Retorna os detalhes de um grupo específico")
    public ResponseEntity<ApiResponse<GroupResponse>> getById(@PathVariable UUID id) {
        var group = getGroupByIdUseCase.execute(id);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

    @GetMapping("/{id}/members/{memberId}")
    @Operation(summary = "Buscar membro do grupo", description = "Retorna os detalhes de um membro específico de um grupo")
    public ResponseEntity<ApiResponse<GroupMemberDetailResponse>> getMemberDetail(
            @PathVariable UUID id,
            @PathVariable UUID memberId
    ) {
        var detail = getGroupMemberDetailUseCase.execute(id, memberId);
        var response = groupMapper.toMemberDetailResponse(detail.group(), detail.membership());

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{id}/works")
    @Operation(summary = "Listar obras do grupo", description = "Retorna obras visíveis do grupo com paginação")
    public ResponseEntity<ApiResponse<PageResponse<RelatedTitleResponse>>> getWorks(
            @PathVariable UUID id,
            @PageParams(defaultSort = "name", defaultDirection = "asc",
                    ignoreRequestSort = true)
            Pageable pageable,
            @CurrentUserId UUID userId) {
        var result = getGroupWorksUseCase.execute(id, pageable, userId)
                .map(RelatedTitleMapper::toResponse);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(result)));
    }

    @GetMapping("/username/{username}")
    @Operation(summary = "Buscar grupo por username", description = "Retorna um grupo pelo seu username (slug)")
    public ResponseEntity<ApiResponse<GroupResponse>> getByUsername(@PathVariable String username) {
        var group = getGroupByUsernameUseCase.execute(username);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

    @PostMapping
    @Operation(summary = "Criar grupo", description = "Cria um novo grupo. O criador se torna líder.")
    public ResponseEntity<ApiResponse<GroupResponse>> create(
            @Valid @RequestBody CreateGroupRequest request,
            @CurrentUserId UUID userId
    ) {
        var input = new CreateGroupUseCase.CreateGroupInput(
                userId,
                request.name(),
                request.username(),
                request.description(),
                request.logo(),
                request.banner(),
                request.website(),
                request.foundedYear()
        );

        var group = createGroupUseCase.execute(input);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(groupMapper.toResponse(group)));
    }

    @PostMapping("/{id}/join")
    @Operation(summary = "Entrar no grupo", description = "Adiciona o usuário logado como membro do grupo")
    public ResponseEntity<ApiResponse<GroupResponse>> join(
            @PathVariable UUID id,
            @CurrentUserId UUID userId
    ) {
        var input = new JoinGroupUseCase.JoinGroupInput(id, userId, GroupRole.TRADUTOR);

        var group = joinGroupUseCase.execute(input);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar grupo", description = "Atualiza informações do grupo (somente líder)")
    public ResponseEntity<ApiResponse<GroupResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateGroupRequest request,
            @CurrentUserId UUID userId
    ) {
        var input = new UpdateGroupUseCase.UpdateGroupInput(
                id, userId,
                request.name(), request.description(),
                request.logo(), request.banner(), request.website()
        );

        var group = updateGroupUseCase.execute(input);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

    @DeleteMapping("/{id}/leave")
    @Operation(summary = "Sair do grupo", description = "Remove o usuário logado do grupo")
    public ResponseEntity<ApiResponse<GroupResponse>> leave(
            @PathVariable UUID id,
            @CurrentUserId UUID userId
    ) {
        var group = leaveGroupUseCase.execute(id, userId);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

    @GetMapping("/title/{titleId}")
    @Operation(summary = "Grupos por título", description = "Retorna grupos que traduzem um título específico com paginação")
    public ResponseEntity<ApiResponse<PageResponse<GroupPreviewResponse>>> getByTitleId(
            @PathVariable String titleId,
            @PageParams(defaultSort = "id", defaultDirection = "asc",
                    ignoreRequestSort = true)
            Pageable pageable
    ) {
        var result = getGroupsByTitleIdUseCase.execute(titleId, pageable);

        var mapped = result.map(groupMapper::toPreviewResponse);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapped)));
    }

    @PostMapping("/{id}/works")
    @Operation(summary = "Adicionar obra", description = "Adiciona uma obra ao portfólio do grupo (membro)")
    public ResponseEntity<ApiResponse<GroupResponse>> addWork(
            @PathVariable UUID id,
            @Valid @RequestBody AddWorkRequest request,
            @CurrentUserId UUID userId
    ) {
        var input = new AddWorkToGroupUseCase.AddWorkInput(
                id, userId,
                request.titleId(), request.title(), request.cover(),
                request.chapters(), request.status(), request.genres()
        );

        var group = addWorkToGroupUseCase.execute(input);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(groupMapper.toResponse(group)));
    }

    @DeleteMapping("/{id}/works/{titleId}")
    @Operation(summary = "Remover obra", description = "Remove uma obra do portfólio do grupo (líder)")
    public ResponseEntity<Void> removeWork(
            @PathVariable UUID id,
            @PathVariable String titleId,
            @CurrentUserId UUID userId
    ) {
        removeWorkFromGroupUseCase.execute(id, userId, titleId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/support")
    @Operation(summary = "Apoiar grupo", description = "Adiciona o usuário logado como apoiador do grupo")
    public ResponseEntity<ApiResponse<GroupResponse>> support(
            @PathVariable UUID id,
            @CurrentUserId UUID userId
    ) {
        var group = supportGroupUseCase.execute(id, userId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(groupMapper.toResponse(group)));
    }

    @DeleteMapping("/{id}/support")
    @Operation(summary = "Deixar de apoiar grupo", description = "Remove o apoio do usuário logado ao grupo")
    public ResponseEntity<ApiResponse<GroupResponse>> unsupport(
            @PathVariable UUID id,
            @CurrentUserId UUID userId
    ) {
        var group = unsupportGroupUseCase.execute(id, userId);

        return ResponseEntity.ok(ApiResponse.success(groupMapper.toResponse(group)));
    }

}
