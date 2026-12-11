/*
 * Copyright (c) 2009-2025 MOIS (MINISTRY OF THE INTERIOR AND SAFETY).
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package egovframework.hdev.imp.ide.wizards.examples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.eclipse.osgi.util.NLS;

import egovframework.hdev.imp.ide.common.DeviceAPIIdeLog;

/**  
 * @Class Name : DeviceAPITemplateInfo
 * @Description : DeviceAPITemplateInfo Class
 * @Modification Information  
 * @
 * @  수정일			수정자		수정내용
 * @ ---------		---------	-------------------------------
 * @ 2012. 8. 22.		이율경		최초생성
 * 
 * @author 디바이스 API 개발환경 팀
 * @since 2012. 8. 22.
 * @version 1.0
 * @see
 * 
 */
public class DeviceAPITemplateInfo {
	
	/** 번들 아이디 */
	public static final String BUNDLE_NAME_TEMPLATE = "egovframework.hdev.imp.ide.wizards.examples.examples";
	
    /** deviceapiExampleFile */
    public static String deviceapiExampleFile;
    
    /** Web POM File */
    public static String webPomFile;

    /** DeviceAPI(hyb) POM File */
    public static String deviceapiPomFile;

    /** Web example File */
    public static String webexample;

    
    /* Table 변경시 유의해야 할 것들
     * egovframework.hdev.imp.ide.wizards.examples.DeviceAPITemplateInfo HDEV_TABLES_COUNT
     * egovframework.hdev.imp.ide.wizards.examples.DeviceAPITemplateInfo FIELD들 (table*, table*desc)
     * egovframework.hdev.imp.ide.wizards.examples.examples.properties 프로퍼티 항목들 (table*, table*desc)
     * egovframework.hdev.imp.ide.wizards.examples.DeviceAPITemplateInfo getTableList()
     * egovframework.hdev.imp.ide.pages.CustomizeTableCreationPage convert2RealTableName() -> 설계를 변경하여 컨버터 삭제 2026-12-10
     * */
    
    /* Table 정리 -v4.3 - 2026-12-10
     * | No | RCP's Table Name   | Template's Real Name | Desc                            | 비고                              |
     * | -- | ------------------ | -------------------- | ------------------------------- | --------------------------------- |
     * | 1  | COMTECOPSEQ        | COMTECOPSEQ          | 표준 샘플 관리                  |                                   |
     * | 2  | ACCELERATOR        | ACCELERATOR          | 가속도 정보 관리                |                                   |
     * | 3  | CONTACT_INFO       | CONTACT_INFO         | 연락처 정보 관리                |                                   |
     * | 4  | FILE_DETAIL_INFO   | FILE_DETAIL_INFO     | 표준 파일 관리                  |                                   |
     * | 5  | FILE_READER_WRITE  | FILE_READER_WRITE    | 파일 정보 관리                  |                                   |
     * | 6  | MEDIA              | MEDIA                | 미디어 정보 관리                |                                   |
     * | 7  | DEVICE             | DEVICE               | 디바이스 정보 관리              |                                   |
     * | 8  | INTERFACE_EGOV     | INTERFACE_EGOV       | Interface 로그인 정보 관리      |                                   |
     * | 9  | COMPASS            | COMPASS              | 방향 정보 관리                  |                                   |
     * | 10 | GPS                | GPS                  | GPS 정보 관리                   |                                   |
     * | 11 | NETWORK            | NETWORK              | 네트워크 정보 관리              |                                   |
     * | 12 | PUSH_DEVICE        | PUSH_DEVICE          | PUSH 알림 기기 관리             |                                   |
     * | 13 | PUSH_MESSAGE       | PUSH_MESSAGE         | PUSH 알림 메시지 관리           |                                   |
     * | 14 | BARCODE_INFO       | BARCODE_INFO         | 바코드 정보 관리                |                                   |
     * | 15 | FILE_OPENER_LIST   | FILE_OPENER_LIST     | 파일 열기 정보 관리             |                                   |
     * | 16 | SOCKET_MESSAGE     | SOCKET_MESSAGE       | 웹소켓 메시지 정보 관리         |                                   |
     * | 17 | STREAMING_MEDIA    | STREAMING_MEDIA      | 스트리밍 미디어 정보 관리       |                                   |
     * | 18 | FACE_MESH_INFO     | FACE_MESH_INFO       | 얼굴 랜드마크 시각화 정보 관리  |                                   |
     * | 19 | IOT_MESSAGE        | IOT_MESSAGE          | IOT 기기 구독 및 제어 정보 관리 |                                   |
     * | 20 | AI_CHAT_INFO       | AI_CHAT_INFO         | AI 채팅 정보 관리               |                                   |
     */

    /** Tables Count */
	public static final int HDEV_TABLES_COUNT = 20;
	
    /** TABLE */
    public static String table1;
    public static String table2;
    public static String table3;
    public static String table4;
    public static String table5;
    public static String table6;
    public static String table7;
    public static String table8;
    public static String table9;
    public static String table10;
    public static String table11;
    public static String table12;
    public static String table13;
    public static String table14;
    public static String table15;
    public static String table16;
    public static String table17;
    public static String table18;
    public static String table19;
    public static String table20;

    
    /** TABLE DESC */
    public static String table1desc;
    public static String table2desc;
    public static String table3desc;
    public static String table4desc;
    public static String table5desc;
    public static String table6desc;
    public static String table7desc;
    public static String table8desc;
    public static String table9desc;
    public static String table10desc;
    public static String table11desc;
    public static String table12desc;
    public static String table13desc;
    public static String table14desc;
    public static String table15desc;
    public static String table16desc;
    public static String table17desc;
    public static String table18desc;
    public static String table19desc;
    public static String table20desc;

    /**
     * 리소스 번들로 부터 속성 값 읽어오기
     */
    static {
        try {
        	NLS.initializeMessages(BUNDLE_NAME_TEMPLATE, DeviceAPITemplateInfo.class);

        } catch (Exception ex) {
        	
            DeviceAPIIdeLog.logError(ex);
        }
    }
    
    public static List<String> getTableList() throws Exception {
    	
    	Class<DeviceAPITemplateInfo> c = DeviceAPITemplateInfo.class;
    	List<String> tableList = new ArrayList<String>();
    	
    	for(int i=1; i< HDEV_TABLES_COUNT+1 ; i++) {
    		
            tableList.add(c.getField("table" + i).get(c).toString());

    	}
    	
    	return tableList;
    }
    
    /**
     * 테이블 설명 가져오기
     * @return HashMap<String,String>
     * @throws Exception 
     */
    public static HashMap<String, String> getTableDesc() throws Exception {
    	
    	Class<DeviceAPITemplateInfo> c = DeviceAPITemplateInfo.class;
    	HashMap<String, String> map = new HashMap<String, String>();
    	
    	for(int i=1; i< HDEV_TABLES_COUNT+1 ; i++) {
    		
    		String tableName = c.getField("table" + i).get(c).toString();
    		String tableDesc = c.getField("table" + i + "desc").get(c).toString();
    		
    		map.put(tableName, tableDesc);
    	}
    	
    	return map;
    }
}
