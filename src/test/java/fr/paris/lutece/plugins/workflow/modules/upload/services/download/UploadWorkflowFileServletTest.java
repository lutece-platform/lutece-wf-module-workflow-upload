/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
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
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.upload.services.download;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.util.signrequest.RequestHashAuthenticator;
import fr.paris.lutece.util.signrequest.security.Sha1HashService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * A request that the servlet cannot serve gets the status of its error, not the one of a failure of the server
 */
public class UploadWorkflowFileServletTest extends LuteceTestCase
{
    private static final String UNKNOWN_FILE = "987654321";

    private int _nIdFile;

    @BeforeEach
    @Override
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setValue( "content".getBytes( ) );
        File file = new File( );
        file.setTitle( "a\"b\\c\r\nX-Other: d.txt" );
        file.setMimeType( "text/plain" );
        file.setSize( 7 );
        file.setPhysicalFile( physicalFile );
        _nIdFile = FileHome.create( file );
    }

    @AfterEach
    @Override
    protected void tearDown( ) throws Exception
    {
        FileHome.remove( _nIdFile );
        super.tearDown( );
    }

    @Test
    public void testWrongIdIsABadRequest( ) throws Exception
    {
        for ( String strId : new String [ ] { null, "", "abc", "-1", "1.5", "99999999999" } )
        {
            assertEquals( HttpServletResponse.SC_BAD_REQUEST, call( strId, true )._nError, "id " + strId );
        }
    }

    /**
     * A link without signature is refused by the authenticator of the default configuration, in the same way for an existing file and an unknown one
     */
    @Test
    public void testLinkWithoutSignatureIsRefused( ) throws Exception
    {
        assertEquals( HttpServletResponse.SC_FORBIDDEN, call( String.valueOf( _nIdFile ), null )._nError );
        assertEquals( HttpServletResponse.SC_FORBIDDEN, call( UNKNOWN_FILE, null )._nError );
    }

    @Test
    public void testUnknownFile( ) throws Exception
    {
        assertEquals( HttpServletResponse.SC_NOT_FOUND, call( UNKNOWN_FILE, true )._nError );
    }

    @Test
    public void testFileIsServed( ) throws Exception
    {
        RecordingResponse response = call( String.valueOf( _nIdFile ), true );
        assertEquals( 0, response._nError );
        assertEquals( "attachment; filename=\"a_b_c__X-Other: d.txt\";", response._mapHeaders.get( "Content-Disposition" ) );
        assertEquals( "text/plain", response._mapHeaders.get( "Content-type" ) );
    }

    /**
     * @param strId
     *            the id of the request
     * @param bAuthenticated
     *            the result of the check of the link, null for the check of the signature
     */
    private static RecordingResponse call( String strId, Boolean bAuthenticated ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        if ( strId != null )
        {
            request.addParameter( DownloadFileService.PARAMETER_ID_FILE, strId );
        }
        RecordingResponse response = new RecordingResponse( );
        new UploadWorkflowFileServlet( )
        {
            @Override
            boolean isRequestAuthenticated( HttpServletRequest httpRequest )
            {
                return bAuthenticated != null ? bAuthenticated
                        : new RequestHashAuthenticator( new Sha1HashService( ), List.of( DownloadFileService.PARAMETER_ID_FILE ), "a key of the test" )
                                .isRequestAuthenticated( httpRequest );
            }
        }.processRequest( request, response );
        return response;
    }

    /**
     * A response keeping the error sent and the headers written
     */
    private static class RecordingResponse extends MockHttpServletResponse
    {
        private int _nError;
        private final Map<String, String> _mapHeaders = new HashMap<>( );

        @Override
        public void sendError( int nError )
        {
            _nError = nError;
        }

        @Override
        public void setHeader( String strName, String strValue )
        {
            _mapHeaders.put( strName, strValue );
        }
    }
}
