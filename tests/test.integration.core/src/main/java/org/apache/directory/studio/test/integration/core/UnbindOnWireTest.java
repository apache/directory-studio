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


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.apache.directory.studio.common.core.jobs.StudioProgressMonitor;
import org.apache.directory.studio.connection.core.Connection;
import org.apache.directory.studio.connection.core.ConnectionParameter;
import org.apache.directory.studio.connection.core.ConnectionParameter.AuthenticationMethod;
import org.apache.directory.studio.connection.core.ConnectionParameter.EncryptionMethod;
import org.apache.directory.studio.connection.core.io.ConnectionWrapper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;


/**
 * Checks on the wire (local socket, no LDAP server needed) that closing a connection through
 * {@link ConnectionWrapper#unbind()} sends an LDAP UnbindRequest (DIRSTUDIO-1295).
 */
public class UnbindOnWireTest
{
    /** The size of an UnbindRequest with a one byte message id: SEQUENCE { INTEGER messageId, [APPLICATION 2] NULL } */
    private static final int UNBIND_REQUEST_SIZE = 7;

    private ConnectionWrapper wrapper;


    @AfterEach
    public void tearDown()
    {
        if ( wrapper != null )
        {
            wrapper.disconnect();
        }
    }


    private static StudioProgressMonitor monitor()
    {
        return new StudioProgressMonitor( new NullProgressMonitor() );
    }


    /**
     * DIRSTUDIO-1295: closing a connection through the wrapper sends an UnbindRequest.
     */
    @Test
    public void testUnbindIsSentOnWire() throws Exception
    {
        byte[] received = captureBytesOnClose( true );
        assertTrue( received.length >= UNBIND_REQUEST_SIZE, "bytes received: " + received.length );
        // UnbindRequest: SEQUENCE { INTEGER messageId, [APPLICATION 2] NULL }
        assertEquals( 0x30, received[0] & 0xFF );
        assertEquals( 0x05, received[1] & 0xFF );
        assertEquals( 0x02, received[2] & 0xFF );
        assertEquals( 0x01, received[3] & 0xFF );
        assertEquals( 0x42, received[5] & 0xFF );
        assertEquals( 0x00, received[6] & 0xFF );
    }


    /**
     * Control: a plain disconnect() only drops the socket, so the capture above really discriminates.
     */
    @Test
    public void testDisconnectSendsNoUnbind() throws Exception
    {
        assertEquals( 0, captureBytesOnClose( false ).length );
    }


    private byte[] captureBytesOnClose( boolean unbind ) throws Exception
    {
        try ( ServerSocket server = new ServerSocket( 0, 1, InetAddress.getLoopbackAddress() ) )
        {
            ConnectionParameter parameter = new ConnectionParameter( null, "127.0.0.1", server.getLocalPort(),
                EncryptionMethod.NONE, AuthenticationMethod.NONE, null, null, null, false, null, 10000L );
            wrapper = new Connection( parameter ).getConnectionWrapper();
            StudioProgressMonitor monitor = monitor();
            wrapper.connect( monitor );
            assertNull( monitor.getException() );

            try ( Socket client = server.accept() )
            {
                // safety net only, the client closes the session so the read below returns on end of stream
                client.setSoTimeout( 3000 );
                if ( unbind )
                {
                    wrapper.unbind();
                }
                else
                {
                    wrapper.disconnect();
                }
                assertFalse( wrapper.isConnected() );

                // the client sends at most one frame before closing the session
                return client.getInputStream().readNBytes( UNBIND_REQUEST_SIZE );
            }
        }
    }
}
