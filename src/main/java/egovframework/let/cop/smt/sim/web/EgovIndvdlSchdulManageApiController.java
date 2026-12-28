package egovframework.let.cop.smt.sim.web;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.egovframe.rte.fdl.crypto.EgovCryptoService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import egovframework.com.cmm.ComDefaultCodeVO;
import egovframework.com.cmm.LoginVO;
import egovframework.com.cmm.ResponseCode;
import egovframework.com.cmm.service.EgovCmmUseService;
import egovframework.com.cmm.service.EgovFileMngService;
import egovframework.com.cmm.service.EgovFileMngUtil;
import egovframework.com.cmm.service.FileVO;
import egovframework.com.cmm.service.ResultVO;
import egovframework.com.cmm.util.ResultVoHelper;
import egovframework.com.cmm.web.EgovFileDownloadController;
import egovframework.let.cop.smt.sim.service.EgovIndvdlSchdulManageService;
import egovframework.let.cop.smt.sim.service.IndvdlSchdulManageVO;
import egovframework.let.cop.smt.sim.service.ScheduleSearchVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 일정관리를 처리하는 Controller Class 구현
 * @since 2009.04.10
 * @see
 * <pre>
 * << 개정이력(Modification Information) >>
 *   수정일      수정자           수정내용
 *  -------    --------    ---------------------------
 *  2009.04.10  장동한          최초 생성
 *  2011.05.31  JJY           경량환경 커스터마이징버전 생성
 *  2026.08.27  content_j     /schedule/wee (EgovIndvdlSchdulManageWeekList) 파라미터 없이 호출 시 NPE 발생하던 버그 수정
 *  2026.10.27               일정 조회 숫자 형식 검증 및 ResultVO 400 응답 추가
 * </pre>
 * @author 조재영
 * @version 1.0
 * @created 09-6-2011 오전 10:08:04
 */
@RestController
@RequiredArgsConstructor
@Tag(name="EgovIndvdlSchdulManageApiController",description = "일정관리")
public class EgovIndvdlSchdulManageApiController {

	private static final DateTimeFormatter SCHEDULE_DATE_FORMAT = DateTimeFormatter
			.ofPattern("uuuuMMddHHmmss").withResolverStyle(ResolverStyle.STRICT);

	private final EgovIndvdlSchdulManageService egovIndvdlSchdulManageService;
	private final EgovCmmUseService cmmUseService;
	private final EgovFileMngService fileMngService;
	private final EgovFileMngUtil fileUtil;
	private final EgovCryptoService cryptoService;
	private final ResultVoHelper resultVoHelper;

	/**
	 * 일정(월별) 목록을 조회한다.
	 * @param request
	 * @param commandMap
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "월별 일정 조회",
			description = "일정(월별) 목록을 조회",
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "조회 성공"),
			@ApiResponse(responseCode = "400", description = "year/month/date 숫자 형식 오류"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님")
	})
    @GetMapping(value = "/schedule/month")
	public ResultVO EgovIndvdlSchdulManageMonthList(
			@ModelAttribute ScheduleSearchVO searchVO,
			@Parameter(hidden = true) @AuthenticationPrincipal LoginVO loginVO) throws Exception {
		
		Map<String, Object> resultMap = new HashMap<String, Object>();

		//일정구분 검색 유지
		resultMap.put("searchKeyword",
			searchVO.getSearchKeyword() != null ? searchVO.getSearchKeyword() : "");
		resultMap.put("searchCondition",
			searchVO.getSearchCondition() != null ? searchVO.getSearchCondition() : "");

		String year = searchVO.getYear();
		parseDateParameter(year);
		Integer month = parseDateParameter(searchVO.getMonth());
		parseDateParameter(searchVO.getDate());

		// 월별 조회는 연도와 월만 필요하며, 입력한 연도의 앞자리 0은 유지한다.
		if (year == null || month == null) {
			Calendar today = Calendar.getInstance();
			year = Integer.toString(today.get(Calendar.YEAR));
			month = today.get(Calendar.MONTH);
		}
		String sSearchDate = year + DateTypeIntForString(month + 1);

		//공통코드 일정종류
		ComDefaultCodeVO voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM030");
		resultMap.put("schdulSe", cmmUseService.selectCmmCodeDetail(voComCode));

		Map<String, Object> paramMap = new HashMap<>();
		paramMap.put("searchMonth", sSearchDate);
		paramMap.put("searchMode", "MONTH");

		// 일정 구분 필터링 추가
		if (searchVO.getSchdulSe() != null && !searchVO.getSchdulSe().isEmpty()) {
			paramMap.put("schdulSe", searchVO.getSchdulSe());
		}

		resultMap.put("resultList", egovIndvdlSchdulManageService.selectIndvdlSchdulManageRetrieve(paramMap));
		resultMap.put("prevRequest", paramMap);
		

		return resultVoHelper.buildFromMap(resultMap, ResponseCode.SUCCESS);
	}

	/**
	 * 일정을 등록 처리 한다.
	 * @param request
	 * @param multiRequest
	 * @param indvdlSchdulManageVO
	 * @param bindingResult
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "일정 등록",
			description = "일정을 등록 처리",
			security = {@SecurityRequirement(name = "Authorization")},
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "등록 성공"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님"),
			@ApiResponse(responseCode = "900", description = "입력값 무결성 오류")
	})
    @PostMapping(value = "/schedule")
	public ResultVO IndvdlSchdulManageRegistActor(
		HttpServletRequest request,
		final MultipartHttpServletRequest multiRequest,
		IndvdlSchdulManageVO indvdlSchdulManageVO,
		BindingResult bindingResult,
		@Parameter(hidden = true) @AuthenticationPrincipal LoginVO loginVO
	) throws Exception {

		if (bindingResult.hasErrors() || !isValidSchedulePeriod(indvdlSchdulManageVO)) {
			return resultVoHelper.buildFromResultVO(new ResultVO(), ResponseCode.INPUT_CHECK_ERROR);
		}

		// 첨부파일 관련 첨부파일ID 생성
		List<FileVO> _result = null;
		String _atchFileId = "";

		final Map<String, MultipartFile> files = multiRequest.getFileMap();

		if (!files.isEmpty()) {
			_result = fileUtil.parseFileInf(files, "DSCH_", 0, "", "");
			_atchFileId = fileMngService.insertFileInfs(_result); //파일이 생성되고나면 생성된 첨부파일 ID를 리턴한다.
		}

		// 리턴받은 첨부파일ID를 세팅한다..
		indvdlSchdulManageVO.setAtchFileId(_atchFileId); // 첨부파일 ID

		//아이디 설정
		indvdlSchdulManageVO.setFrstRegisterId(loginVO.getUniqId());
		indvdlSchdulManageVO.setLastUpdusrId(loginVO.getUniqId());

		indvdlSchdulManageVO.setSchdulDeptName("관리자부서");
		indvdlSchdulManageVO.setSchdulDeptId("ORGNZT_0000000000000");
		indvdlSchdulManageVO.setSchdulChargerName("관리자");
		indvdlSchdulManageVO.setSchdulChargerId("USRCNFRM_00000000000");
		egovIndvdlSchdulManageService.insertIndvdlSchdulManage(indvdlSchdulManageVO);

		return resultVoHelper.buildFromMap(new HashMap<String, Object>(), ResponseCode.SUCCESS);

	}

	/**
	 * 일정 목록을 상세조회한다.
	 * @param commandMap
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "일정 상세조회",
			description = "일정 목록을 상세조회. 대상이 없으면 ResultVO의 resultCode 404를 반환",
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "조회 성공")
	})
    @GetMapping(value = "/schedule/{schdulId}")
	public ResultVO EgovIndvdlSchdulManageDetail(
		@Parameter(name = "schdulId", description = "일정 Id", in = ParameterIn.PATH, example="SCHDUL_0000000000001")	
		@PathVariable("schdulId") String schdulId,
		@Parameter(hidden = true) @AuthenticationPrincipal LoginVO user)
		throws Exception {
		Map<String, Object> resultMap = new HashMap<String, Object>();

		IndvdlSchdulManageVO indvdlSchdulManageVO = new IndvdlSchdulManageVO();
		indvdlSchdulManageVO.setSchdulId(schdulId);

		IndvdlSchdulManageVO scheduleDetail = egovIndvdlSchdulManageService
			.selectIndvdlSchdulManageDetail(indvdlSchdulManageVO);
		if (scheduleDetail == null) {
			return resultVoHelper.buildFromMap(resultMap, ResponseCode.NOT_FOUND);
		}
		resultMap.put("scheduleDetail", scheduleDetail);

		//일정시작일자(시)
		resultMap.put("schdulBgndeHH", getTimeHH());
		//일정시작일자(분)
		resultMap.put("schdulBgndeMM", getTimeMM());
		//일정종료일자(시)
		resultMap.put("schdulEnddeHH", getTimeHH());
		//일정정료일자(분)
		resultMap.put("schdulEnddeMM", getTimeMM());

		//공통코드  중요도 조회
		ComDefaultCodeVO voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM019");
		resultMap.put("schdulIpcrCode", cmmUseService.selectCmmCodeDetail(voComCode));
		//공통코드  일정구분 조회
		voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM030");
		resultMap.put("schdulSe", cmmUseService.selectCmmCodeDetail(voComCode));
		//공통코드  반복구분 조회
		voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM031");
		resultMap.put("reptitSeCode", cmmUseService.selectCmmCodeDetail(voComCode));

		// 첨부파일 확인
		if (scheduleDetail.getAtchFileId() != null && !scheduleDetail.getAtchFileId().isEmpty()) {
			FileVO fileVO = new FileVO();
			fileVO.setAtchFileId(scheduleDetail.getAtchFileId());
			List<FileVO> resultFiles = fileMngService.selectFileInfs(fileVO);
			
			// FileId를 유추하지 못하도록 암호화하여 표시한다. (2022.12.06 추가) - 파일아이디가 유추 불가능하도록 조치
			for (FileVO file : resultFiles) {
				String toEncrypt = file.atchFileId;
				file.setAtchFileId(Base64.getEncoder().encodeToString(cryptoService.encrypt(toEncrypt.getBytes(),EgovFileDownloadController.ALGORITM_KEY)));
			}
						
			resultMap.put("resultFiles", resultFiles);
		}
		resultMap.put("user", user);

		return resultVoHelper.buildFromMap(resultMap, ResponseCode.SUCCESS);
	}

	/**
	* 일정을 삭제한다..
	* @param request
	* @param schdulId
	* @return ResultVO
	* @throws Exception
	*/
    @Operation(
			summary = "일정 삭제",
			description = "일정을 삭제 처리",
			security = {@SecurityRequirement(name = "Authorization")},
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "등록 성공"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님")
	})
    @DeleteMapping(value = "/schedule/{schdulId}")
    public ResultVO EgovIndvdlSchdulManageDelete(
    		@Parameter(name = "schdulId", description = "일정 Id", in = ParameterIn.PATH, example="SCHDUL_0000000000001")	
    		@PathVariable("schdulId") String schdulId
    		) throws Exception {
		IndvdlSchdulManageVO indvdlSchdulManageVO = new IndvdlSchdulManageVO();
		indvdlSchdulManageVO.setSchdulId(schdulId);
		
		egovIndvdlSchdulManageService.deleteIndvdlSchdulManage(indvdlSchdulManageVO);//schdulId

		return resultVoHelper.buildFromMap(new HashMap<String, Object>(), ResponseCode.SUCCESS);
	}

	/**
	 * 일정을 수정 처리 한다.
	 * @param multiRequest
	 * @param indvdlSchdulManageVO
	 * @param bindingResult
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "일정 수정",
			description = "일정을 수정 처리",
			security = {@SecurityRequirement(name = "Authorization")},
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "등록 성공"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님"),
			@ApiResponse(responseCode = "900", description = "입력값 무결성 오류")
	})
    @PutMapping(value = "/schedule/{schdulId}")
	public ResultVO IndvdlSchdulManageModifyActor(
		final MultipartHttpServletRequest multiRequest,
		IndvdlSchdulManageVO indvdlSchdulManageVO,
		BindingResult bindingResult,
		@Parameter(name = "schdulId", description = "일정 Id", in = ParameterIn.PATH, example="SCHDUL_0000000000001")	
		@PathVariable("schdulId") String schdulId,
		@Parameter(hidden = true) @AuthenticationPrincipal LoginVO user)
		throws Exception {
    	
		Map<String, Object> resultMap = new HashMap<String, Object>();

		indvdlSchdulManageVO.setSchdulId(schdulId);
		if (bindingResult.hasErrors() || !isValidSchedulePeriod(indvdlSchdulManageVO)) {
			return resultVoHelper.buildFromMap(resultMap, ResponseCode.INPUT_CHECK_ERROR);
		}

		/* *****************************************************************
		// 아이디 설정
		****************************************************************** */
		indvdlSchdulManageVO.setFrstRegisterId(user.getUniqId());
		indvdlSchdulManageVO.setLastUpdusrId(user.getUniqId());
		/* *****************************************************************
		// 첨부파일 관련 ID 생성 start....
		****************************************************************** */
		// 26.03.04 KISA 보안취약점 조치
		// null check 추가
		String rawAtchFileId = indvdlSchdulManageVO.getAtchFileId();
		String _atchFileId = rawAtchFileId != null ? rawAtchFileId : "";

		final Map<String, MultipartFile> files = multiRequest.getFileMap();

		if (!files.isEmpty()) {
			String atchFileAt = multiRequest.getAttribute("atchFileAt") == null ? "" : (String)multiRequest.getAttribute("atchFileAt");
			if ("N".equals(atchFileAt) || _atchFileId.equals("") || _atchFileId.equals("undefined")) {
				//기존 첨부 파일이 존재하지 않는 경우
				List<FileVO> _result = fileUtil.parseFileInf(files, "DSCH_", 0, _atchFileId, "");
				_atchFileId = fileMngService.insertFileInfs(_result);

				// 첨부파일 ID 세팅
				indvdlSchdulManageVO.setAtchFileId(_atchFileId); // 첨부파일 ID

			} else {
				//기존 첨부 파일이 하나라도 존재하는 경우
				FileVO fvo = new FileVO();
				fvo.setAtchFileId(_atchFileId);
				int _cnt = fileMngService.getMaxFileSN(fvo);
				List<FileVO> _result = fileUtil.parseFileInf(files, "DSCH_", _cnt, _atchFileId, "");
				fileMngService.updateFileInfs(_result);
			}
		}

		/* *****************************************************************
		// 일정관리정보 업데이트 처리
		****************************************************************** */
		egovIndvdlSchdulManageService.updateIndvdlSchdulManage(indvdlSchdulManageVO);

		return resultVoHelper.buildFromMap(resultMap, ResponseCode.SUCCESS);
	}

	/**
	 * 일정(일별) 목록을 조회한다.
	 * @param commandMap
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "일별 일정 조회",
			description = "일정(일별) 목록을 조회",
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "조회 성공"),
			@ApiResponse(responseCode = "400", description = "year/month/date 숫자 형식 오류"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님")
	})
    @GetMapping(value = "/schedule/daily")
    public ResultVO EgovIndvdlSchdulManageDailyList(
    		@ModelAttribute ScheduleSearchVO searchVO) throws Exception {
		QueryDate date = resolveQueryDate(searchVO);
		Map<String, Object> resultMap = new HashMap<String, Object>();

		//일정구분 검색 유지
		resultMap.put("searchKeyword",
			searchVO.getSearchKeyword() != null ? searchVO.getSearchKeyword() : "");
		resultMap.put("searchCondition",
			searchVO.getSearchCondition() != null ? searchVO.getSearchCondition() : "");

		//공통코드 일정종류
		ComDefaultCodeVO voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM030");
		resultMap.put("schdulSe", cmmUseService.selectCmmCodeDetail(voComCode));

		Map<String, Object> paramMap = new HashMap<>();
		paramMap.put("searchMode", "DAILY");
		paramMap.put("searchDay", formatQueryDate(date));

		// 일정 구분 필터링 추가
		if (searchVO.getSchdulSe() != null && !searchVO.getSchdulSe().isEmpty()) {
			paramMap.put("schdulSe", searchVO.getSchdulSe());
		}

		resultMap.put("year", date.year());
		resultMap.put("month", date.month());
		resultMap.put("day", date.day());

		resultMap.put("resultList", egovIndvdlSchdulManageService.selectIndvdlSchdulManageRetrieve(paramMap));

		return resultVoHelper.buildFromMap(resultMap, ResponseCode.SUCCESS);
	}

	/**
	 * 일정(주간별) 목록을 조회한다.
	 * @param commandMap
	 * @return resultVO
	 * @throws Exception
	 */
    @Operation(
			summary = "주간별 일정 조회",
			description = "일정(주간별) 목록을 조회",
			tags = {"EgovIndvdlSchdulManageApiController"}
	)
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "조회 성공"),
			@ApiResponse(responseCode = "400", description = "year/month/date 숫자 형식 오류"),
			@ApiResponse(responseCode = "403", description = "인가된 사용자가 아님")
	})
    @GetMapping(value = "/schedule/week")
	public ResultVO EgovIndvdlSchdulManageWeekList(
			@ModelAttribute ScheduleSearchVO searchVO)
		throws Exception {
		QueryDate date = resolveQueryDate(searchVO);
		Map<String, Object> resultMap = new HashMap<String, Object>();

		//일정구분 검색 유지
		resultMap.put("searchKeyword",
			searchVO.getSearchKeyword() != null ? searchVO.getSearchKeyword() : "");
		resultMap.put("searchCondition",
			searchVO.getSearchCondition() != null ? searchVO.getSearchCondition() : "");

		//공통코드 일정종류
		ComDefaultCodeVO voComCode = new ComDefaultCodeVO();
		voComCode.setCodeId("COM030");
		resultMap.put("schdulSe", cmmUseService.selectCmmCodeDetail(voComCode));

		String schdulBgnde = formatQueryDate(date);

		SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
		Calendar calNext = Calendar.getInstance();

		calNext.set(date.year(), date.month(), date.day());

		calNext.add(Calendar.DATE, 6);
		
		//종료일자
		String schdulEndde = dateFormat.format(calNext.getTime());
		
		Map<String, Object> paramMap = new HashMap<>();

		paramMap.put("searchMode", "WEEK");
		paramMap.put("schdulBgnde", schdulBgnde);
		paramMap.put("schdulEndde", schdulEndde);

		// 일정 구분 필터링 추가
		if (searchVO.getSchdulSe() != null && !searchVO.getSchdulSe().isEmpty()) {
			paramMap.put("schdulSe", searchVO.getSchdulSe());
		}

		resultMap.put("resultList", egovIndvdlSchdulManageService.selectIndvdlSchdulManageRetrieve(paramMap));

		return resultVoHelper.buildFromMap(resultMap, ResponseCode.SUCCESS);
	}

	private record QueryDate(int year, int month, int day) {
	}

	private String formatQueryDate(QueryDate date) {
		return date.year() + DateTypeIntForString(date.month() + 1) + DateTypeIntForString(date.day());
	}

	// 일간·주간 조회는 전달된 값을 모두 검증한 뒤, 하나라도 생략됐다면 오늘을 사용한다.
	private static QueryDate resolveQueryDate(ScheduleSearchVO searchVO) {
		Integer year = parseDateParameter(searchVO.getYear());
		Integer month = parseDateParameter(searchVO.getMonth());
		Integer day = parseDateParameter(searchVO.getDate());
		if (year == null || month == null || day == null) {
			Calendar today = Calendar.getInstance();
			return new QueryDate(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DATE));
		}
		return new QueryDate(year, month, day);
	}

	private static final class InvalidScheduleDateException extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

	@ExceptionHandler(InvalidScheduleDateException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ResultVO handleInvalidScheduleDate() {
		ResultVO result = new ResultVO();
		result.setResultCode(HttpStatus.BAD_REQUEST.value());
		result.setResultMessage(ResponseCode.INPUT_CHECK_ERROR.getMessage());
		return result;
	}

	// 일정 입력 변환만 400으로 분류한다. 서비스 내부의 숫자 변환 실패는 서버 오류다.
	private static Integer parseDateParameter(String value) {
		if (value == null) {
			return null;
		}
		if (value.isEmpty()) {
			throw new InvalidScheduleDateException();
		}
		for (int i = 0; i < value.length(); i++) {
			char digit = value.charAt(i);
			if (digit < '0' || digit > '9') {
				throw new InvalidScheduleDateException();
			}
		}
		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException overflow) {
			throw new InvalidScheduleDateException();
		}
	}

	/**
	 * 시간을 LIST를 반환한다.
	 * @return  List
	 * @throws
	 */
	private List<ComDefaultCodeVO> getTimeHH() {
		ArrayList<ComDefaultCodeVO> listHH = new ArrayList<ComDefaultCodeVO>();
		//HashMap hmHHMM;
		for (int i = 0; i < 24; i++) {
			String sHH = "";
			String strI = String.valueOf(i);
			if (i < 10) {
				sHH = "0" + strI;
			} else {
				sHH = strI;
			}

			ComDefaultCodeVO codeVO = new ComDefaultCodeVO();
			codeVO.setCode(sHH);
			codeVO.setCodeNm(sHH);

			listHH.add(codeVO);
		}

		return listHH;
	}

	/**
	 * 분을 LIST를 반환한다.
	 * @return  List
	 * @throws
	 */
	private List<ComDefaultCodeVO> getTimeMM() {
		ArrayList<ComDefaultCodeVO> listMM = new ArrayList<ComDefaultCodeVO>();
		//HashMap hmHHMM;
		for (int i = 0; i < 60; i++) {

			String sMM = "";
			String strI = String.valueOf(i);
			if (i < 10) {
				sMM = "0" + strI;
			} else {
				sMM = strI;
			}

			ComDefaultCodeVO codeVO = new ComDefaultCodeVO();
			codeVO.setCode(sMM);
			codeVO.setCodeNm(sMM);

			listMM.add(codeVO);
		}
		return listMM;
	}

	/**
	 * 0을 붙여 반환
	 * @return  String
	 * @throws
	 */
	public String DateTypeIntForString(int iInput) {
		return (iInput < 10) ? "0" + iInput : String.valueOf(iInput);
	}

	/**
	 * 정확한 14자리 날짜/시간인지 검증
	 * @return  boolean
	 */
	private boolean isValidSchedulePeriod(IndvdlSchdulManageVO schedule) {
		String begin = schedule.getSchdulBgnde();
		String end = schedule.getSchdulEndde();

		if (begin == null || end == null || !begin.matches("[0-9]{14}") || !end.matches("[0-9]{14}")) {
			return false;
		}

		try {
			LocalDateTime beginDate = LocalDateTime.parse(begin, SCHEDULE_DATE_FORMAT);
			LocalDateTime endDate = LocalDateTime.parse(end, SCHEDULE_DATE_FORMAT);

			return beginDate.getYear() > 0 && endDate.getYear() > 0 && !beginDate.isAfter(endDate);
		} catch (DateTimeParseException e) {
			return false;
		}
	}
}
