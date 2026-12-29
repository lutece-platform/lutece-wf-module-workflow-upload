/*
 * Copyright (c) 2002-2016, Mairie de Paris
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

import fr.paris.lutece.portal.business.file.File;
import fr.paris.lutece.portal.business.file.FileHome;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import java.io.IOException;
import java.io.OutputStream;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Servlet serving ticketing files
 */
public class UploadWorkflowFileServlet extends HttpServlet
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /**
     * Generated serial Id
     */
    private static final long serialVersionUID = -3589685443968252550L;

    private static final String TARGET = "UploadWorkflowFileServlet";

    /**
     * Processes requests for both HTTP <code>GET</code> and <code>POST</code> methods. A request that cannot be served gets the status of its error: 400 when
     * the id of the file is not a number, 403 when the link is not signed or expired, 404 when the file does not exist. The signature is checked before the
     * file is read: a refused link does not tell whether the file exists.
     *
     * @param request
     *            servlet request
     * @param httpResponse
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    protected void processRequest( HttpServletRequest request, HttpServletResponse httpResponse ) throws ServletException, IOException
    {
        int nIdFile = getIdFile( request );

        if ( nIdFile < 0 )
        {
            LOGGER.debug( "Workflow upload file servlet: the parameter {} is not the id of a file", DownloadFileService.PARAMETER_ID_FILE );
            httpResponse.sendError( HttpServletResponse.SC_BAD_REQUEST );
            return;
        }

        if ( !isRequestAuthenticated( request ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_FILE_DENIED, SecurityRefusalLog.REASON_NOT_ALLOWED, SecurityRefusalLog.frontOfficeAccount( request ),
                    request, TARGET );
            httpResponse.sendError( HttpServletResponse.SC_FORBIDDEN );
            return;
        }

        File file = FileHome.findByPrimaryKey( nIdFile );
        PhysicalFile physicalFile = file == null || file.getPhysicalFile( ) == null ? null
                : PhysicalFileHome.findByPrimaryKey( file.getPhysicalFile( ).getIdPhysicalFile( ) );

        if ( physicalFile == null || physicalFile.getValue( ) == null )
        {
            LOGGER.debug( "Workflow upload file servlet: the file {} or its content does not exist", nIdFile );
            httpResponse.sendError( HttpServletResponse.SC_NOT_FOUND );
            return;
        }

        httpResponse.setHeader( "Content-Disposition", "attachment; filename=\"" + getSafeFileName( file.getTitle( ) ) + "\";" );
        httpResponse.setHeader( "Content-type", file.getMimeType( ) );
        httpResponse.addHeader( "Content-Encoding", "UTF-8" );
        httpResponse.addHeader( "Pragma", "public" );
        httpResponse.addHeader( "Expires", "0" );
        httpResponse.addHeader( "Cache-Control", "must-revalidate,post-check=0,pre-check=0" );

        try
        {
            OutputStream os = httpResponse.getOutputStream( );
            os.write( physicalFile.getValue( ) );
            // We do not close the output stream in finaly clause because it is
            // the response stream,
            // and an error message needs to be displayed if an exception occurs
            os.close( );
        }
        catch( IOException e )
        {
            // the browser closed the connection
            LOGGER.debug( "The file {} could not be sent: {}", nIdFile, e.getClass( ).getSimpleName( ) );
        }
    }

    /**
     * Reads the id of the file
     *
     * @param request
     *            the request
     * @return the id, -1 if the parameter is missing, is not a number or is too large
     */
    private static int getIdFile( HttpServletRequest request )
    {
        String strIdFile = request.getParameter( DownloadFileService.PARAMETER_ID_FILE );
        return StringUtils.isNumeric( strIdFile ) ? NumberUtils.toInt( strIdFile, -1 ) : -1;
    }

    /**
     * The file name written in the header: no quote, backslash nor line break of the name sent by the user
     *
     * @param strFileName
     *            the stored file name
     * @return the name to write in the header
     */
    private static String getSafeFileName( String strFileName )
    {
        return StringUtils.defaultString( strFileName ).replaceAll( "[\"\\\\\\r\\n]", "_" );
    }

    /**
     * Handles the HTTP <code>GET</code> method.
     *
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doGet( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
    {
        processRequest( request, response );
    }

    /**
     * Handles the HTTP <code>POST</code> method.
     *
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doPost( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
    {
        processRequest( request, response );
    }

    /**
     * Returns a short description of the servlet.
     *
     * @return message
     */
    @Override
    public String getServletInfo( )
    {
        return "Servlet serving file content";
    }

    /**
     * Checks if the request is authenticated or not
     *
     * @param request
     *            the HTTP request
     * @return {@code true} if the request is authenticated, {@code false} otherwise
     */
    boolean isRequestAuthenticated( HttpServletRequest request )
    {
        return RequestAuthenticationService.getRequestAuthenticator( ).isRequestAuthenticated( request );
    }
}
