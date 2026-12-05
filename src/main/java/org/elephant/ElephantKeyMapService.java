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

package org.elephant;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import org.mastodon.ui.keymap.KeymapParser;
import org.scijava.plugin.Parameter;
import org.scijava.plugin.Plugin;
import org.scijava.plugin.PluginService;
import org.scijava.service.AbstractService;
import org.scijava.service.Service;
import org.scijava.ui.behaviour.io.InputTriggerDescription;
import org.scijava.ui.behaviour.io.yaml.YamlConfigIO;

/**
 * Helper class to inject the Elephant keymap.
 * 
 * @author Ko Sugawara
 */
@Plugin( type = Service.class )
public class ElephantKeyMapService extends AbstractService
{
	@Parameter
	private PluginService pluginService;

	private static final String KEYMAPS_PATH = System.getProperty( "user.home" ) + "/.mastodon/keymaps/";

	private static final String ELEPHANT_KEYMAP_FILENAME = "Elephant.yaml";

	private static final String ELEPHANT_KEYMAP_NAME = "Elephant";

	/**
	 * Mappings that must be present in the Elephant keymap. They are added to
	 * an existing user keymap if the corresponding action is not configured
	 * there yet, e.g., to unmap default shortcuts of newly introduced actions
	 * in Mastodon/BigDataViewer that conflict with ELEPHANT shortcuts.
	 */
	private static final InputTriggerDescription[] REQUIRED_MAPPINGS = new InputTriggerDescription[] {
			// Since bigdataviewer-core 10.6.5 (used from Mastodon 1.0.0-beta-36),
			// "toggle blending mode" is mapped to "U" by default, which
			// overrides "[elephant] update detection labels" in BDV windows.
			new InputTriggerDescription( new String[] { "not mapped" }, "toggle blending mode", "bdv" ),
	};

	public ElephantKeyMapService()
	{
		// Create a directory if not exists
		try
		{
			Files.createDirectories( Paths.get( KEYMAPS_PATH ) );
		}
		catch ( final IOException e )
		{
			e.printStackTrace();
		}
		// Copy a file if not exists
		final File elephantKeymapFile = new File( KEYMAPS_PATH + ELEPHANT_KEYMAP_FILENAME );
		if ( !elephantKeymapFile.exists() )
		{
			try ( final InputStream in = ElephantKeyMapService.class.getResourceAsStream( "/org/elephant/" + ELEPHANT_KEYMAP_FILENAME ) )
			{
				Files.copy( in, elephantKeymapFile.toPath() );
			}
			catch ( final IOException e )
			{
				e.printStackTrace();
			}
		}
		else
		{
			addMissingMappings( elephantKeymapFile );
		}
		new KeymapParser().addKeymap( ELEPHANT_KEYMAP_NAME ).dump();
	}

	/**
	 * Add {@link #REQUIRED_MAPPINGS} to an existing keymap file if their actions
	 * are not configured there yet. Existing mappings are kept as they are.
	 *
	 * @param keymapFile
	 *            the keymap file to update.
	 */
	private static void addMissingMappings( final File keymapFile )
	{
		try
		{
			final List< InputTriggerDescription > descriptions = YamlConfigIO.read( keymapFile.getAbsolutePath() );
			// Do not overwrite a keymap file that could not be parsed.
			if ( descriptions.isEmpty() )
				return;
			boolean modified = false;
			for ( final InputTriggerDescription required : REQUIRED_MAPPINGS )
			{
				final boolean exists = descriptions.stream()
						.anyMatch( description -> required.getAction().equals( description.getAction() ) );
				if ( !exists )
				{
					descriptions.add( required );
					modified = true;
				}
			}
			if ( modified )
				YamlConfigIO.write( descriptions, keymapFile.getAbsolutePath() );
		}
		catch ( final Exception e )
		{
			e.printStackTrace();
		}
	}

}
