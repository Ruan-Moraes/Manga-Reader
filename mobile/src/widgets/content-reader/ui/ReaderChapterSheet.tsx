import { useMemo, useState } from 'react';
import { View } from 'react-native';
import { useTranslation } from 'react-i18next';

import { useTheme } from '@/shared/theme';
import { AppText, BottomSheet, Icon, Input, PressableBox as Pressable, SegmentedControl } from '@/shared/ui';

const CHAPTER_SORT_OPTIONS = ['numeric', 'alphabetic'] as const;
type ChapterSort = (typeof CHAPTER_SORT_OPTIONS)[number];

function normalizeChapterSearch(value: string, language: string) {
    return value.toLocaleLowerCase(language).normalize('NFD').replace(/\p{M}/gu, '').trim();
}

/** Chapters of the work being read (063); only the local work reader provides them. */
export interface ReaderChapterNavigation {
    items: readonly { id: string; title: string }[];
    currentId: string;
    onSelect(id: string): void;
}

export function ReaderChapterSheet({ chapters, visible, onClose }: { chapters: ReaderChapterNavigation; visible: boolean; onClose(): void }) {
    const { t, i18n } = useTranslation('reader');
    const { metrics, minimumTouchTarget, radii, spacing, tokens } = useTheme();
    const [chapterQuery, setChapterQuery] = useState('');
    const [chapterSort, setChapterSort] = useState<ChapterSort>('numeric');
    const language = i18n.resolvedLanguage ?? i18n.language;
    const visibleChapters = useMemo(() => {
        const query = normalizeChapterSearch(chapterQuery, language);
        const collator = new Intl.Collator(language, { numeric: chapterSort === 'numeric', sensitivity: 'base' });
        return chapters.items
            .filter(item => normalizeChapterSearch(item.title, language).includes(query))
            .sort((left, right) => collator.compare(left.title, right.title));
    }, [chapterQuery, chapterSort, chapters, language]);

    const closeChapterList = () => {
        onClose();
        setChapterQuery('');
    };

    return (
        <BottomSheet visible={visible} onClose={closeChapterList} closeLabel={t('kit.close')} title={t('kit.chapterListTitle')}>
            <View>
                <Input
                    accessibilityLabel={t('kit.chapterSearch')}
                    placeholder={t('kit.chapterSearch')}
                    value={chapterQuery}
                    onChange={setChapterQuery}
                    autoCapitalize="none"
                    returnKeyType="search"
                    leading={<Icon name="search-outline" size={metrics.icon.md} decorative />}
                />
                <SegmentedControl
                    label={t('kit.chapterSort')}
                    value={chapterSort}
                    options={CHAPTER_SORT_OPTIONS}
                    optionLabel={option => t(`kit.chapterSortOptions.${option}`)}
                    onChange={setChapterSort}
                />
            </View>
            <View style={{ gap: spacing.xs }}>
                {visibleChapters.length === 0 ? (
                    <AppText variant="caption" tone="muted" accessibilityLiveRegion="polite">
                        {t('kit.chapterSearchEmpty')}
                    </AppText>
                ) : null}
                {visibleChapters.map(item => {
                    const selected = item.id === chapters.currentId;
                    return (
                        <Pressable
                            key={item.id}
                            accessibilityRole="radio"
                            accessibilityState={{ selected, checked: selected }}
                            accessibilityLabel={item.title}
                            accessibilityHint={selected ? t('kit.currentChapter') : undefined}
                            onPress={() => {
                                closeChapterList();
                                if (!selected) chapters.onSelect(item.id);
                            }}
                            style={({ pressed }) => ({
                                alignItems: 'center',
                                backgroundColor: pressed ? tokens.surfacePressed : selected ? tokens.surfaceSelected : 'transparent',
                                borderRadius: radii.control,
                                flexDirection: 'row',
                                gap: spacing.md,
                                minHeight: Math.max(minimumTouchTarget, metrics.row.single),
                                paddingHorizontal: spacing.sm,
                            })}
                        >
                            <AppText variant="label" tone={selected ? 'accent' : 'default'} style={{ flex: 1 }} numberOfLines={2}>
                                {item.title}
                            </AppText>
                            {selected ? <Icon name="checkmark" size={metrics.icon.md} /> : null}
                        </Pressable>
                    );
                })}
            </View>
        </BottomSheet>
    );
}
