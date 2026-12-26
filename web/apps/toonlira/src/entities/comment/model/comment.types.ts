import { type User } from '@entities/user/@x/comment';

export type CommentData = {
    id: string;
    parentCommentId: string | null;

    user: User;

    isOwner: boolean;
    isHighlighted: boolean;
    edited: boolean;

    createdAt: string;
    updatedAt: string;

    textContent: string | null;
    imageContent: string | null;

    dislikeCount: string;
    likeCount: string;

    language?: string;

    replyCount?: number;

    userReaction?: 'LIKE' | 'DISLIKE' | null;
};

export type CommentWithChildren = CommentData & {
    children: CommentWithChildren[];
};

export type CommentReactions = Record<string, string | null | undefined>;

export type CommentCallbacks = {
    targetId: string;
    targetType: string;
    /** Profundidade real máxima antes do link "continuar conversa" no desktop. */
    maxDepth: number;
    reactionsMap: CommentReactions;
    onClickProfile: (user: User) => void;
    onClickEdit: (id: string, newTextContent: string | null, newImageContent: string | null) => void;
    onClickDelete: (id: string) => void;
    onClickReply: (id: string, targetId: string, textContent: string | null, imageContent: string | null) => void;
    onLike: (id: string) => void;
    onDislike: (id: string) => void;
};

export type CommentProps = CommentCallbacks & {
    data: CommentWithChildren;
    depth?: number;
    parentUserName?: string | null;
};
