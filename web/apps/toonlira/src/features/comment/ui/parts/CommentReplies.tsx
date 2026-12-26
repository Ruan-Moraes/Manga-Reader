import { useCallback, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { ArrowRight, MessagesSquare } from 'lucide-react';

import { getCommentReplies, type CommentWithChildren } from '@entities/comment';

type CommentRepliesProps = {
    parentCommentId: string;
    replies: CommentWithChildren[];
    replyCount?: number;
    /** Nome do autor do comentário dono deste bloco (contexto da lista plana). */
    parentName: string;
    /** No limite de profundidade, mostra o link "continuar conversa" em vez de aninhar. */
    reachedMaxDepth: boolean;
    /** Render aninhado de cada resposta (delegado ao Comment pai — evita import circular). */
    renderReply: (reply: CommentWithChildren) => ReactNode;
    /** Render de folha (sem respostas próprias) para a lista plana além do teto. */
    renderLeaf: (node: CommentWithChildren, parentName: string) => ReactNode;
};

/** Conta todos os descendentes (para o contador do "continuar conversa"). */
const countDeep = (replies: CommentWithChildren[]): number =>
    replies.reduce((acc, reply) => acc + 1 + Math.max(countDeep(reply.children), reply.replyCount ?? 0), 0);

/** Achata a subárvore em preorder, registrando o autor pai de cada nó (contexto "respondendo a"). */
const flattenDescendants = (nodes: CommentWithChildren[], parentName: string): { node: CommentWithChildren; parentName: string }[] =>
    nodes.flatMap(node => [{ node, parentName }, ...flattenDescendants(node.children, node.user.name)]);

/**
 * Bloco de respostas com lazy-loading paginado (DT-50).
 * Dentro do teto: aninha (rail + cotovelo). No teto ou em modo `rootsOnly`:
 * busca respostas sob demanda via `GET /api/comments/{id}/replies` e achata
 * além da profundidade máxima para preservar o layout mobile e desktop.
 */
const CommentReplies = ({
    parentCommentId,
    replies,
    replyCount = 0,
    parentName,
    reachedMaxDepth,
    renderReply,
    renderLeaf,
}: CommentRepliesProps) => {
    const { t } = useTranslation('comment');
    const initiallyLoaded = replies.length > 0;
    const [open, setOpen] = useState(initiallyLoaded);
    const [continued, setContinued] = useState(false);
    const [lazyReplies, setLazyReplies] = useState<CommentWithChildren[]>([]);
    const [nextPage, setNextPage] = useState(0);
    const [hasMorePages, setHasMorePages] = useState(false);
    const [isLoading, setIsLoading] = useState(false);

    const mergedReplies = useMemo(() => {
        if (lazyReplies.length === 0) return replies;
        const seen = new Set(replies.map(r => r.id));
        const extra = lazyReplies.filter(r => !seen.has(r.id));
        return [...replies, ...extra];
    }, [replies, lazyReplies]);

    const totalDirectCount = Math.max(mergedReplies.length, replyCount);

    const fetchPage = useCallback(
        async (pageToLoad: number) => {
            setIsLoading(true);
            try {
                const res = await getCommentReplies(parentCommentId, pageToLoad, 20);
                const mapped: CommentWithChildren[] = res.content.map(item => ({
                    ...item,
                    children: [],
                }));
                setLazyReplies(prev => {
                    const existing = new Set(prev.map(p => p.id));
                    return [...prev, ...mapped.filter(m => !existing.has(m.id))];
                });
                setNextPage(pageToLoad + 1);
                setHasMorePages(!res.last && res.page + 1 < res.totalPages);
            } finally {
                setIsLoading(false);
            }
        },
        [parentCommentId],
    );

    const handleToggleOpen = () => {
        const willOpen = !open;
        setOpen(willOpen);
        if (willOpen && mergedReplies.length === 0 && replyCount > 0 && !isLoading) {
            void fetchPage(0);
        }
    };

    const handleContinue = () => {
        setContinued(true);
        if (mergedReplies.length < replyCount && nextPage === 0 && !isLoading) {
            void fetchPage(0);
        }
    };

    return (
        <div className="cs-replies">
            <button type="button" className="cs-collapse" onClick={handleToggleOpen}>
                <span className="bar" />
                {open ? t('thread.hide', { count: totalDirectCount }) : t('thread.show', { count: totalDirectCount })}
            </button>

            {open &&
                (reachedMaxDepth ? (
                    continued ? (
                        <>
                            {flattenDescendants(mergedReplies, parentName).map(({ node, parentName: pName }) => (
                                <div className="cs-thread" key={node.id}>
                                    {renderLeaf(node, pName)}
                                </div>
                            ))}
                            {isLoading && <div className="py-1 text-ui-tiny text-ui-fg-subtle">{t('thread.loading')}</div>}
                            {hasMorePages && !isLoading && (
                                <button type="button" className="cs-continue" onClick={() => void fetchPage(nextPage)}>
                                    <span>{t('thread.loadMore')}</span>
                                </button>
                            )}
                        </>
                    ) : (
                        <button type="button" className="cs-continue" onClick={handleContinue}>
                            <MessagesSquare className="size-3.5" aria-hidden="true" />
                            <span>{t('thread.continue', { count: Math.max(countDeep(mergedReplies), totalDirectCount) })}</span>
                            <ArrowRight className="size-3.5" aria-hidden="true" />
                        </button>
                    )
                ) : (
                    <>
                        {mergedReplies.map(reply => (
                            <div className="cs-thread" key={reply.id}>
                                {renderReply(reply)}
                            </div>
                        ))}
                        {isLoading && <div className="py-1 text-ui-tiny text-ui-fg-subtle">{t('thread.loading')}</div>}
                        {(hasMorePages || (mergedReplies.length < replyCount && nextPage === 0 && initiallyLoaded)) && !isLoading && (
                            <button type="button" className="cs-continue" onClick={() => void fetchPage(nextPage)}>
                                <span>{t('thread.loadMore')}</span>
                            </button>
                        )}
                    </>
                ))}
        </div>
    );
};

export default CommentReplies;
