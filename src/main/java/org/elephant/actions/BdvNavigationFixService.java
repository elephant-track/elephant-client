/*-
 * #%L
 * elephant
 * %%
 * Copyright (C) 2019 - 2026 Ko Sugawara
 * %%
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 * 
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * #L%
 */
package org.elephant.actions;

import org.elephant.actions.mixins.WindowManagerMixin;
import org.mastodon.mamut.ProjectModel;
import org.mastodon.mamut.model.Link;
import org.mastodon.mamut.model.Spot;
import org.mastodon.mamut.views.bdv.MamutViewBdv;
import org.mastodon.model.NavigationHandler;
import org.mastodon.model.NavigationListener;

import bdv.viewer.AbstractViewerPanel;
import bdv.viewer.animate.TranslationAnimator;
import net.imglib2.realtransform.AffineTransform3D;

/**
 * Workaround for a bug in Mastodon 1.0.0-beta-36, where
 * {@code OverlayNavigation.navigateToVertex()} computes the target transform
 * but never applies it to the viewer panel (the call to
 * {@code panel.setTransformAnimator()} was lost in "Revert workaround for BDV
 * bug"). As a result, navigating to a vertex in a BDV window only changes the
 * timepoint, which breaks e.g. "bdv click navigate to vertex" (W key) and
 * {@link BackTrackAction}.
 * <p>
 * This service adds a {@link NavigationListener} to each BDV window that
 * applies the translation using the same logic as Mastodon's
 * {@code MinimalNavigationBehaviour} (the etiquette used in BDV windows). With
 * a Mastodon version without the bug, the same target is set twice, which is
 * harmless.
 *
 * @author Ko Sugawara
 */
public class BdvNavigationFixService extends AbstractElephantService implements WindowManagerMixin
{

	private static final long serialVersionUID = 1L;

	/** Same values as {@code OverlayNavigation} uses for BDV windows. */
	private static final int SCREEN_BORDER_X = 100;

	private static final int SCREEN_BORDER_Y = 100;

	private static final int ANIMATION_DURATION = 300;

	@Override
	public void init( final ProjectModel pluginAppModel )
	{
		super.init( pluginAppModel, null );
		forEachBdvView( this::install );
		addBdvCreatedListener( this::install );
	}

	private void install( final MamutViewBdv bdv )
	{
		final AbstractViewerPanel panel = bdv.getViewerPanelMamut();
		final NavigationHandler< Spot, Link > navigationHandler = bdv.getGroupHandle().getModel( getAppModel().NAVIGATION );
		final NavigationListener< Spot, Link > listener = new VertexNavigationListener( panel );
		navigationHandler.listeners().add( listener );
		bdv.onClose( () -> navigationHandler.listeners().remove( listener ) );
	}

	private static class VertexNavigationListener implements NavigationListener< Spot, Link >
	{

		private final AbstractViewerPanel panel;

		private final double[] pos = new double[ 3 ];

		private final double[] vPos = new double[ 3 ];

		VertexNavigationListener( final AbstractViewerPanel panel )
		{
			this.panel = panel;
		}

		@Override
		public void navigateToVertex( final Spot vertex )
		{
			final int width = panel.getWidth();
			final int height = panel.getHeight();
			final AffineTransform3D t = panel.state().getViewerTransform();
			vertex.localize( pos );
			t.apply( pos, vPos );

			double dx = t.get( 0, 3 );
			if ( vPos[ 0 ] < SCREEN_BORDER_X )
				dx += SCREEN_BORDER_X - vPos[ 0 ];
			else if ( vPos[ 0 ] > width - SCREEN_BORDER_X )
				dx += width - SCREEN_BORDER_X - vPos[ 0 ];

			double dy = t.get( 1, 3 );
			if ( vPos[ 1 ] < SCREEN_BORDER_Y )
				dy += SCREEN_BORDER_Y - vPos[ 1 ];
			else if ( vPos[ 1 ] > height - SCREEN_BORDER_Y )
				dy += height - SCREEN_BORDER_Y - vPos[ 1 ];

			final double dz = -vPos[ 2 ] + t.get( 2, 3 );

			final TranslationAnimator animator = new TranslationAnimator( t, new double[] { dx, dy, dz }, ANIMATION_DURATION );
			animator.setTime( System.currentTimeMillis() );
			panel.setTransformAnimator( animator );
			panel.requestRepaint();
		}

		@Override
		public void navigateToEdge( final Link edge )
		{
			// Mastodon handles edge navigation correctly.
		}
	}

}
