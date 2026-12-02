/*
 *  Licensed to the Apache Software Foundation (ASF) under one
 *  or more contributor license agreements.  See the NOTICE file
 *  distributed with this work for additional information
 *  regarding copyright ownership.  The ASF licenses this file
 *  to you under the Apache License, Version 2.0 (the
 *  "License"); you may not use this file except in compliance
 *  with the License.  You may obtain a copy of the License at
 *  
 *    http://www.apache.org/licenses/LICENSE-2.0
 *  
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License. 
 *  
 */

package org.apache.directory.studio.test.integration.core;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.directory.api.ldap.model.entry.DefaultEntry;
import org.apache.directory.api.ldap.model.message.SearchScope;
import org.apache.directory.api.ldap.model.message.controls.PagedResults;
import org.apache.directory.api.ldap.model.message.controls.PagedResultsImpl;
import org.apache.directory.api.ldap.model.name.Dn;
import org.apache.directory.studio.common.core.jobs.StudioProgressMonitor;
import org.apache.directory.studio.connection.core.Connection;
import org.apache.directory.studio.connection.core.ConnectionParameter;
import org.apache.directory.studio.connection.core.ConnectionParameter.AuthenticationMethod;
import org.apache.directory.studio.connection.core.ConnectionParameter.EncryptionMethod;
import org.apache.directory.studio.connection.core.event.ConnectionEventRegistry;
import org.apache.directory.studio.ldapbrowser.core.jobs.ExportDsmlRunnable;
import org.apache.directory.studio.ldapbrowser.core.jobs.ExportDsmlRunnable.ExportDsmlJobType;
import org.apache.directory.studio.ldapbrowser.core.model.SearchParameter;
import org.apache.directory.studio.ldapbrowser.core.model.impl.BrowserConnection;
import org.apache.directory.studio.test.integration.junit5.LdapServersSource;
import org.apache.directory.studio.test.integration.junit5.SkipTestIfLdapServerIsNotAvailableInterceptor;
import org.apache.directory.studio.test.integration.junit5.TestFixture;
import org.apache.directory.studio.test.integration.junit5.TestLdapServer;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;


/**
 * Tests the DSML export: a paged search must export all entries (DIRSTUDIO-1214) and leave the search
 * parameter of the caller untouched, and a cancelled export must not write a truncated file.
 */
@ExtendWith(SkipTestIfLdapServerIsNotAvailableInterceptor.class)
public class ExportDsmlTest
{
    /** The number of entries below the base DN. */
    private static final int ENTRY_COUNT = 25;

    /** The base DN of the test entries. */
    private static final Dn BASE_DN = TestFixture.dn( "ou=dsml-paging", TestFixture.CONTEXT_DN );

    /** The directory the DSML files are written to. */
    @TempDir
    Path tempDir;


    @BeforeAll
    public static void suspendEvents()
    {
        ConnectionEventRegistry.suspendEventFiringInCurrentThread();
    }


    @AfterAll
    public static void resumeEvents()
    {
        ConnectionEventRegistry.resumeEventFiringInCurrentThread();
    }


    /**
     * Exports all entries as DSML request and as DSML response, without a paged results control and with page
     * sizes smaller, equal and larger than the number of entries.
     */
    @ParameterizedTest
    @LdapServersSource
    public void testPagedDsmlExportContainsAllEntries( TestLdapServer ldapServer ) throws Exception
    {
        TestFixture.createContextEntry( ldapServer );
        deleteEntries( ldapServer );

        ConnectionParameter parameter = connectionParameter( ldapServer );
        BrowserConnection browserConnection = new BrowserConnection( new Connection( parameter ) );

        try
        {
            createEntries( ldapServer );

            for ( ExportDsmlJobType type : ExportDsmlJobType.values() )
            {
                for ( int pageSize : new int[]
                    { 0, 4, ENTRY_COUNT, 100 } )
                {
                    Path file = tempDir.resolve( "export-" + type + "-" + pageSize + ".dsml" );

                    SearchParameter search = new SearchParameter();
                    search.setSearchBase( BASE_DN );
                    search.setFilter( "(objectClass=*)" );
                    search.setScope( SearchScope.ONELEVEL );

                    PagedResults control = null;
                    if ( pageSize > 0 )
                    {
                        control = new PagedResultsImpl();
                        control.setSize( pageSize );
                        search.getControls().add( control );
                    }
                    byte[] cookie = control != null ? control.getCookie() : null;

                    StudioProgressMonitor monitor = new StudioProgressMonitor( new NullProgressMonitor() );
                    new ExportDsmlRunnable( file.toString(), browserConnection, search, type ).run( monitor );
                    assertNull( monitor.getException(), type + ", page size " + pageSize );
                    assertFalse( monitor.errorsReported(), type + ", page size " + pageSize );

                    String dsml = Files.readString( file );
                    String element = type == ExportDsmlJobType.RESPONSE ? "<searchResultEntry" : "<addRequest";
                    assertEquals( ENTRY_COUNT, count( dsml, element ), type + ", page size " + pageSize );

                    // one search, so exactly one search result done whatever the number of pages
                    if ( type == ExportDsmlJobType.RESPONSE )
                    {
                        assertEquals( 1, count( dsml, "<searchResultDone" ), type + ", page size " + pageSize );
                    }

                    // the cookie of the request control must be the one of the caller, not the last response cookie
                    assertArrayEquals( cookie, control != null ? control.getCookie() : null,
                        type + ", page size " + pageSize );
                }
            }
        }
        finally
        {
            browserConnection.getConnection().getConnectionWrapper().disconnect();
            deleteEntries( ldapServer );
        }
    }


    /**
     * A cancelled export must not write a truncated DSML file.
     */
    @ParameterizedTest
    @LdapServersSource
    public void testCancelledExportWritesNoFile( TestLdapServer ldapServer ) throws Exception
    {
        TestFixture.createContextEntry( ldapServer );

        SearchParameter search = new SearchParameter();
        search.setSearchBase( TestFixture.CONTEXT_DN );
        search.setFilter( "(objectClass=*)" );
        search.setScope( SearchScope.OBJECT );

        Path file = tempDir.resolve( "cancelled.dsml" );
        BrowserConnection browserConnection = new BrowserConnection(
            new Connection( connectionParameter( ldapServer ) ) );

        try
        {
            StudioProgressMonitor monitor = new StudioProgressMonitor( new NullProgressMonitor() );
            monitor.setCanceled( true );

            new ExportDsmlRunnable( file.toString(), browserConnection, search, ExportDsmlJobType.RESPONSE )
                .run( monitor );

            assertFalse( Files.exists( file ) );
        }
        finally
        {
            browserConnection.getConnection().getConnectionWrapper().disconnect();
        }
    }


    private static ConnectionParameter connectionParameter( TestLdapServer ldapServer )
    {
        return new ConnectionParameter( null, ldapServer.getHost(), ldapServer.getPort(), EncryptionMethod.NONE,
            AuthenticationMethod.SIMPLE, ldapServer.getAdminDn(), ldapServer.getAdminPassword(), null, false, null,
            30000L );
    }


    private static void createEntries( TestLdapServer ldapServer )
    {
        ldapServer.withAdminConnection( connection -> {
            connection.add( new DefaultEntry( BASE_DN, "objectClass", "top", "objectClass", "organizationalUnit",
                "ou", "dsml-paging" ) );
            for ( int i = 1; i <= ENTRY_COUNT; i++ )
            {
                connection.add( new DefaultEntry( TestFixture.dn( "ou=e" + i, BASE_DN ), "objectClass", "top",
                    "objectClass", "organizationalUnit", "ou", "e" + i ) );
            }
        } );
    }


    private static void deleteEntries( TestLdapServer ldapServer )
    {
        ldapServer.withAdminConnection( connection -> {
            if ( connection.exists( BASE_DN ) )
            {
                for ( int i = 1; i <= ENTRY_COUNT; i++ )
                {
                    Dn child = TestFixture.dn( "ou=e" + i, BASE_DN );
                    if ( connection.exists( child ) )
                    {
                        connection.delete( child );
                    }
                }
                connection.delete( BASE_DN );
            }
            assertFalse( connection.exists( BASE_DN ) );
        } );
    }


    private static int count( String text, String needle )
    {
        int count = 0;
        for ( int i = text.indexOf( needle ); i >= 0; i = text.indexOf( needle, i + needle.length() ) )
        {
            count++;
        }
        return count;
    }
}
