import { useTranslation } from 'react-i18next';

import { ROUTES } from '@shared/constant/ROUTES';
import useAppNavigate from '@shared/hook/useAppNavigate';
import { Button } from '@ui/Button';
import { SquareAvatar } from '@ui/SquareAvatar';

import { avatarColorFromId, initialsFromName } from '../forumData';
import type { HoveredUser } from './ForumTopicCard';

export const UserHoverCard = ({ hovered }: { hovered: HoveredUser }) => {
    const { t } = useTranslation('forum');
    const navigate = useAppNavigate();
    const { author } = hovered;

    const top = Math.min(window.innerHeight - 220, hovered.at.bottom + 8);
    const left = Math.min(window.innerWidth - 280, hovered.at.left);
    const level = Math.max(1, Math.floor((author.postCount ?? 0) / 5) + 1);
    const roleClass = author.role === 'moderator' ? 'mod' : author.role === 'admin' ? 'admin' : '';

    return (
        <div className="forum-userhover" style={{ top, left }}>
            <div className="forum-userhover-head">
                <SquareAvatar
                    initials={initialsFromName(author.name)}
                    color={avatarColorFromId(author.id || author.name)}
                    size={48}
                />
                <div>
                    <div className="forum-userhover-name">{author.name}</div>
                    <div className="forum-userhover-handle">@{author.name.toLowerCase().replace(/\s+/g, '')}</div>
                </div>
            </div>
            <div className="forum-userhover-body">
                <div className="forum-userhover-row">
                    <span className="ui-label">{t('ui.level')}</span>
                    <span className="forum-userhover-v">{level}</span>
                </div>
                {roleClass && (
                    <div className="forum-userhover-row">
                        <span className="ui-label">{t('ui.role')}</span>
                        <span className={`forum-userhover-role ${roleClass}`}>
                            {author.role === 'moderator' ? t('ui.roleMod') : t('ui.roleAdmin')}
                        </span>
                    </div>
                )}
            </div>
            <div className="forum-userhover-actions">
                <Button variant="raised" block onClick={() => navigate(ROUTES.USER_DETAIL(author.id))}>
                    {t('ui.viewProfile')}
                </Button>
            </div>
        </div>
    );
};
