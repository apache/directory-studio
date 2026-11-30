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
package org.apache.directory.studio.test.integration.ui.bots;


/**
 * The properties dialog of a connection.
 */
public class ConnectionPropertiesDialogBot extends DialogBot
{
    private static final String APPLY_AND_CLOSE = "Apply and Close";
    private static final String AUTHENTICATION = "Authentication";
    private static final String AUTHENTICATION_METHOD = "Authentication Method";
    private static final String SIMPLE_AUTHENTICATION = "Simple Authentication";


    public ConnectionPropertiesDialogBot( String connectionName )
    {
        super( "Properties for \"" + connectionName + "\"" );
    }


    public void selectAuthenticationTab()
    {
        bot.tabItem( AUTHENTICATION ).activate();
    }


    public String getAuthenticationMethod()
    {
        return bot.comboBoxInGroup( AUTHENTICATION_METHOD ).getText();
    }


    public void selectSimpleAuthentication()
    {
        bot.comboBoxInGroup( AUTHENTICATION_METHOD ).setSelection( SIMPLE_AUTHENTICATION );
    }


    public boolean isApplyAndCloseButtonEnabled()
    {
        return isButtonEnabled( APPLY_AND_CLOSE );
    }


    public void clickApplyAndCloseButton()
    {
        clickButton( APPLY_AND_CLOSE );
    }
}
