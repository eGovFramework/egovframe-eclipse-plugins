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
     * egovframework.hdev.imp.ide.wizards.examples.DeviceAPITemplateInfo FIELD들 (table*, table*desc
     * egovframework.hdev.imp.ide.wizards.examples.examples.properties 프로퍼티 항목들 (table*, table*desc)
     * egovframework.hdev.imp.ide.pages.GenerateTemplatePage getTableInputItems()의 fileNames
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

    
    //public static String template1name;
    //public static String template1desc;
    //public static String template1example;
    //
    //public static String template2name;
    //public static String template2desc;
    //public static String template2example;
    //
    //public static String template3name;
    //public static String template3desc;
    //public static String template3example;
    //
    //public static String template4name;
    //public static String template4desc;
    //public static String template4example;
    //
    //public static String template5name;
    //public static String template5desc;
    //public static String template5example;
    //
    //public static String template6name;
    //public static String template6desc;
    //public static String template6example;
    //
    //public static String template7name;
    //public static String template7desc;
    //public static String template7example;
    //
    //public static String template8name;
    //public static String template8desc;
    //public static String template8example;
    //
    //public static String template9name;
    //public static String template9desc;
    //public static String template9example;
    //
    //public static String template10name;
    //public static String template10desc;
    //public static String template10example;
    //
    //public static String template11name;
    //public static String template11desc;
    //public static String template11example;
    //
    //public static String template12name;
    //public static String template12desc;
    //public static String template12example;
    //
    //public static String template13name;
    //public static String template13desc;
    //public static String template13example;
    //
    //public static String template14name;
    //public static String template14desc;
    //public static String template14example;
    //
    //public static String template15name;
    //public static String template15desc;
    //public static String template15example;
    //
    //public static String template16name;
    //public static String template16desc;
    //public static String template16example;
    //
    //public static String template17name;
    //public static String template17desc;
    //public static String template17example;
    //
    //public static String template18name;
    //public static String template18desc;
    //public static String template18example;
    //
    //public static String template19name;
    //public static String template19desc;
    //public static String template19example;
    //
    //public static String template20name;
    //public static String template20desc;
    //public static String template20example;
    //
    //public static String template21name;
    //public static String template21desc;
    //public static String template21example;
    //
    //public static String template22name;
    //public static String template22desc;
    //public static String template22example;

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
    
    ///**
    // * 템플릿 정보 가져오기
    // * @param tamplateName
    // * @return HashMap<String,String>
    // * @throws Exception 
    // */
    //public static HashMap<String, String> getTemplateInfo(String tamplateName) throws Exception {
    //	
    //	HashMap<String, String> map =  new HashMap<String, String>();
    //	
    //	String templateType = "";
    //	
    //	if("Sample_Template".equals(tamplateName)) {
    //		
    //		templateType = "template1";
    //	} else if("Contacts".equals(tamplateName)) {
    //		
    //		templateType = "template2";
    //	} else if("GPS".equals(tamplateName)) {
    //		
    //		templateType = "template3";
    //	} else if("Accelerator".equals(tamplateName)) {
    //		
    //		templateType = "template4";
    //	} else if("Compass".equals(tamplateName)) {
    //		
    //		templateType = "template5";
    //	} else if("Camera".equals(tamplateName)) {
    //		
    //		templateType = "template6";
    //	} else if("Vibrator".equals(tamplateName)) {
    //		
    //		templateType = "template7";
    //	} else if("Media".equals(tamplateName)) {
    //		
    //		templateType = "template8";
    //	} else if("FileReadWriter".equals(tamplateName)) {
    //		
    //		templateType = "template9";
    //	} else if("Device".equals(tamplateName)) {
    //		
    //		templateType = "template10";
    //	} else if("Network".equals(tamplateName)) {
    //		
    //		templateType = "template11";
    //	} else if("Interface".equals(tamplateName)) {
    //		
    //		templateType = "template12";    		
    //	} else if("BarcodeScanner".equals(tamplateName)) {
    //		
    //		templateType = "template13";
    //	} else if("DeviceFilemgmt".equals(tamplateName)) {
    //		
    //		templateType = "template14";
    //	} else if("FileOpener".equals(tamplateName)) {
    //		
    //		templateType = "template15";
    //	} else if("JailBreakDetection".equals(tamplateName)) {
    //		
    //		templateType = "template16";
    //	} else if("PushNotiflcations".equals(tamplateName)) {
    //		
    //		templateType = "template17";
    //	} else if("SocketIO".equals(tamplateName)) {
    //		
    //		templateType = "template18";
    //	} else if("Sqlite".equals(tamplateName)) {
    //		
    //		templateType = "template19";
    //	} else if("StreamingMedia".equals(tamplateName)) {
    //		
    //		templateType = "template20";
    //	} else if("UnZip".equals(tamplateName)) {
    //		
    //		templateType = "template21";
    //	} else if("WebResourceUpdate".equals(tamplateName)) {
    //		
    //		templateType = "template22";
    //	} 
    //	
    //	Class<DeviceAPITemplateInfo> c = DeviceAPITemplateInfo.class;
    //	
    //	map.put("name", c.getField(templateType + "name").get(c).toString());
    //	map.put("desc", c.getField(templateType + "desc").get(c).toString());
    //	map.put("example", c.getField(templateType + "example").get(c).toString());
    //	
    //	return map;
    //}
    
    public static List<String> getTableList() throws Exception {
    	
    	Class<DeviceAPITemplateInfo> c = DeviceAPITemplateInfo.class;
    	List<String> tableList = new ArrayList<String>();
    	
    	for(int i=1; i< HDEV_TABLES_COUNT+1 ; i++) {
    		
    		//switch (i) {
	    	//	case 2:  // CONTACT_INFO                         (v5.0 no longer use)
	    	//	case 5:  // COMPASS                              (v5.0 no longer use)
	    	//	case 6:  // CAMERA                               (v5.0 no longer use)
	    	//	case 7:  // VIBRATOR                             (v5.0 no longer use)
	    	//	case 13: // BARCODESCANNER -> BARCODE_INFO       (v5.0 no longer use)
	    	//	case 16: // JAILBREAKDETECTION -> DETECTION      (v5.0 no longer use)
	    	//	case 17: // PUSHNOTIFLCATIONS -> PUSH_DEVICE     (v5.0 no longer use)
	        //    case 18: // SOCKETIO -> CODE
	        //    case 19: // SQLITE -> CODE
	        //    case 20: // STREAMINGMEDIA -> CODE
	        //    case 21: // UNZIP -> CODE
	        //    case 22: // WEBRESOURCEUPDATE -> RESOURCE_UPDATE (v5.0 no longer use)
	        //        break;
	        //    default:
	        //		tableList.add(c.getField("table" + i).get(c).toString());
	        //        break;
    		//}
    		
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
