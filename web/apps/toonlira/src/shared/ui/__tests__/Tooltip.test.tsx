import { useState } from 'react';
import { describe, it, expect } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';

import { FloatingPortalContext } from '@ui/FloatingPortalContext';
import { Tooltip } from '@ui/Tooltip';

describe('Tooltip — portalizado e acessível (DT-58)', () => {
    it('renderiza o balão no document.body fora de ancestrais overflow-hidden e fecha com Escape', () => {
        render(
            <div data-testid="clipping-ancestor" className="overflow-hidden">
                <Tooltip content="Dica completa sem corte" side="top" delay={0}>
                    <button type="button">Ação</button>
                </Tooltip>
            </div>,
        );

        const trigger = screen.getByRole('button', { name: 'Ação' });
        expect(screen.queryByRole('tooltip')).not.toBeInTheDocument();

        fireEvent.mouseEnter(trigger);

        const tooltip = screen.getByRole('tooltip');
        expect(tooltip).toHaveTextContent('Dica completa sem corte');
        expect(tooltip).toHaveClass('fixed', 'z-ui-tooltip');
        expect(screen.getByTestId('clipping-ancestor').contains(tooltip)).toBe(false);
        expect(document.body.contains(tooltip)).toBe(true);

        fireEvent.keyDown(window, { key: 'Escape' });
        expect(screen.queryByRole('tooltip')).not.toBeInTheDocument();
    });

    it('respeita FloatingPortalContext quando renderizado dentro de um Modal (<dialog>)', () => {
        const ModalHarness = () => {
            const [portalEl, setPortalEl] = useState<HTMLDivElement | null>(null);
            return (
                <div>
                    <div ref={setPortalEl} data-testid="modal-portal-root" />
                    <FloatingPortalContext.Provider value={portalEl}>
                        <Tooltip content="Dentro do modal" side="left" delay={0}>
                            <button type="button">Foco</button>
                        </Tooltip>
                    </FloatingPortalContext.Provider>
                </div>
            );
        };

        render(<ModalHarness />);

        fireEvent.focus(screen.getByRole('button', { name: 'Foco' }));

        const tooltip = screen.getByRole('tooltip');
        expect(screen.getByTestId('modal-portal-root').contains(tooltip)).toBe(true);
    });
});
