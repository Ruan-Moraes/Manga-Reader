import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { CheckCircle2, Compass, MessagesSquare, Newspaper, type LucideIcon } from 'lucide-react';

import { ROUTES } from '@shared/constant/ROUTES';
import { QUERY_KEYS } from '@shared/constant/QUERY_KEYS';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { Avatar } from '@ui/Avatar';
import { Badge } from '@ui/Badge';
import { Button } from '@ui/Button';
import { Modal } from '@ui/Modal';
import { Pagination } from '@ui/Pagination';
import { Skeleton } from '@ui/Skeleton';
import { MangaCard, type RelatedTitle } from '@entities/manga';
import { getGroupMemberDetail, type Group, type GroupMember } from '@entities/group';
import type { PageResponse } from '@shared/service/http';

import { useBookmark } from '@features/library';

const Heading = ({ children }: { children: React.ReactNode }) => (
    <div className="mb-3 text-ui-tiny font-ui-extrabold uppercase tracking-[0.08em] text-ui-accent-fg">{children}</div>
);

const SocialRow = ({ icon: Icon, label, value }: { icon: LucideIcon; label: string; value: string }) => (
    <div className="flex items-center gap-2.5 border-t border-ui-border py-2 first:border-t-0">
        <div className="flex size-7 shrink-0 items-center justify-center rounded-ui-xs bg-ui-accent-10 text-ui-accent-fg">
            <Icon className="size-3.5" strokeWidth={2} aria-hidden="true" />
        </div>
        <div className="min-w-0 flex-1">
            <div className="text-ui-tiny font-ui-bold uppercase tracking-[0.08em] text-ui-fg-muted">{label}</div>
            <div className="truncate text-ui-small tracking-mr text-ui-fg">{value}</div>
        </div>
    </div>
);

export const GroupAbout = ({ group }: { group: Group }) => {
    const { t } = useTranslation('group');

    return (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-[minmax(0,1fr)_280px]">
            <div>
                <Heading>{t('profile.aboutHeading')}</Heading>
                <p className="mb-[18px] text-ui-body leading-[1.7] text-ui-gray-200">{group.description}</p>

                <Heading>{t('profile.genresHeading')}</Heading>
                <div className="mb-[18px] flex flex-wrap gap-1.5">
                    {group.genres.map(g => (
                        <Badge key={g} variant="neutral">
                            {g}
                        </Badge>
                    ))}
                </div>
            </div>

            <aside className="self-start rounded-ui-sm border border-ui-border bg-ui-gray-900 p-3.5">
                <Heading>{t('profile.whereToFind')}</Heading>
                {group.website && <SocialRow icon={Newspaper} label={t('profile.socialSite')} value={group.website} />}
                {group.username && <SocialRow icon={Compass} label="Twitter" value={`@${group.username}`} />}
                {!group.website && !group.username && <div className="py-2 text-ui-small text-ui-fg-muted">{t('profile.noSocials')}</div>}
                <span className="hidden">
                    <MessagesSquare />
                </span>
            </aside>
        </div>
    );
};

type GroupWorksProps = {
    group: Group;
    page?: PageResponse<RelatedTitle>;
    pageIndex: number;
    loading: boolean;
    error: boolean;
    onRetry: () => void;
    onPageChange: (page: number) => void;
    onOpenTitle: (id: string) => void;
};

export const GroupWorks = ({ group, page, pageIndex, loading, error, onRetry, onPageChange, onOpenTitle }: GroupWorksProps) => {
    const { t } = useTranslation('group');
    const { isSaved, toggleBookmark } = useBookmark();

    const works = page?.content;

    if (loading && !page) return <Skeleton variant="rect" height={240} className="w-full rounded-ui-sm" />;
    if (error) {
        return (
            <div className="flex flex-col items-center gap-3 px-5 py-10 text-center text-ui-small text-ui-fg-muted">
                {t('profile.worksError')}
                <Button variant="ghost" size="sm" onClick={onRetry}>{t('profile.retry')}</Button>
            </div>
        );
    }
    if (!works?.length) return <div className="px-5 py-10 text-center text-ui-small text-ui-fg-muted">{t('profile.worksEmpty')}</div>;

    return (
        <div>
            <Heading>{t('profile.worksCount', { count: page?.totalElements ?? group.totalTitles })}</Heading>
            <div className="grid grid-cols-[repeat(auto-fill,minmax(140px,1fr))] gap-3.5">
                {works.map(w => (
                    <MangaCard
                        key={w.id}
                        size="sm"
                        manga={{ id: w.id, title: w.name, cover: w.cover ?? undefined, chapter: 0, genre: [] }}
                        onClick={() => onOpenTitle(w.id)}
                        inLibrary={isSaved(w.id)}
                        onToggleLibrary={() => toggleBookmark(w.id)}
                    />
                ))}
            </div>
            {(page?.totalPages ?? 0) > 1 && (
                <div className="mt-6">
                    <Pagination page={pageIndex + 1} total={page!.totalPages} onChange={value => onPageChange(value - 1)} />
                </div>
            )}
        </div>
    );
};

export const GroupTeam = ({ group }: { group: Group }) => {
    const { t } = useTranslation('group');
    const navigate = useAppNavigate();
    const [selectedMember, setSelectedMember] = useState<GroupMember | null>(null);

    const detailQuery = useQuery({
        queryKey: [QUERY_KEYS.GROUP_MEMBER, group.id, selectedMember?.id],
        queryFn: () => getGroupMemberDetail(group.id, selectedMember!.id),
        enabled: Boolean(group.id && selectedMember?.id),
    });

    const detail = detailQuery.data;

    return (
        <div>
            <Heading>{t('profile.teamCount', { count: group.members.length })}</Heading>
            <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-2.5">
                {group.members.map(m => (
                    <button
                        key={m.id}
                        type="button"
                        onClick={() => setSelectedMember(m)}
                        className="ui-focus-ring flex cursor-pointer items-center gap-3 rounded-ui-sm border border-ui-border bg-ui-gray-900 p-3 text-left transition-colors hover:border-ui-accent-border"
                    >
                        <Avatar src={m.avatar || undefined} name={m.name} size={40} />
                        <div className="min-w-0 flex-1">
                            <div className="truncate text-ui-small font-ui-bold tracking-mr text-ui-fg">{m.name}</div>
                            <div className="text-ui-tiny font-ui-bold tracking-mr text-ui-accent-fg">{m.role}</div>
                        </div>
                    </button>
                ))}
            </div>

            <Modal
                open={Boolean(selectedMember)}
                onClose={() => setSelectedMember(null)}
                title={t('member.profileTitle')}
                size="sm"
            >
                {selectedMember && (
                    <div className="flex flex-col gap-4">
                        <div className="flex items-center gap-3.5">
                            <Avatar
                                src={detail?.avatar || selectedMember.avatar || undefined}
                                name={detail?.name || selectedMember.name}
                                size={56}
                            />
                            <div className="min-w-0 flex-1">
                                <div className="flex items-center gap-1.5">
                                    <span className="truncate text-ui-body font-ui-extrabold text-ui-fg">
                                        {detail?.name || selectedMember.name}
                                    </span>
                                    {detail?.verified && (
                                        <CheckCircle2
                                            className="size-4 shrink-0 text-ui-accent-fg"
                                            aria-label={t('header.verifiedAria')}
                                        />
                                    )}
                                </div>
                                {detail?.username && (
                                    <div className="text-ui-tiny text-ui-fg-subtle">@{detail.username}</div>
                                )}
                                <div className="mt-1 text-ui-tiny font-ui-bold text-ui-accent-fg">
                                    {detail?.role || selectedMember.role}
                                </div>
                            </div>
                        </div>

                        <p className="rounded-ui-xs border border-ui-border bg-ui-surface-muted p-3 text-ui-small leading-relaxed text-ui-fg-muted">
                            {detail?.bio || selectedMember.bio || t('member.noBio')}
                        </p>

                        {(detail?.joinedAt || selectedMember.joinedAt) && (
                            <div className="text-ui-tiny text-ui-fg-subtle">
                                {t('member.joinedAt', { date: detail?.joinedAt || selectedMember.joinedAt })}
                            </div>
                        )}

                        <Button
                            variant="primary"
                            block
                            onClick={() => {
                                const targetId = detail?.id || selectedMember.id;
                                setSelectedMember(null);
                                navigate(ROUTES.USER_DETAIL(targetId));
                            }}
                        >
                            {t('member.viewFullProfile')}
                        </Button>
                    </div>
                )}
            </Modal>
        </div>
    );
};

export const GroupDiscussion = ({ onViewForum }: { onViewForum: () => void }) => {
    const { t } = useTranslation('group');

    return (
        <div>
            <Heading>{t('profile.discussionHeading')}</Heading>
            <div className="rounded-ui-sm border border-ui-border bg-ui-gray-900 px-5 py-10 text-center">
                <div className="mb-3 text-ui-small leading-normal text-ui-gray-200">{t('profile.discussionText')}</div>
                <Button variant="ghost" onClick={onViewForum}>
                    {t('profile.viewInForum')}
                </Button>
            </div>
        </div>
    );
};
