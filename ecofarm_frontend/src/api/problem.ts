import type { Problem } from '@/api/types/batch'

/**
 * Dịch lỗi API sang câu tiếng Việt nói được việc phải làm.
 *
 * Backend trả `message` tiếng Anh theo mã lỗi. Câu đó không dành cho người dùng
 * cuối đọc, nên ở đây ánh xạ theo `code` (ổn định) chứ không dò chuỗi `message`.
 * Mã nào chưa có trong bảng thì dùng câu chung của `fallback`.
 */
const MESSAGES: Record<number, string> = {
  429: 'Bạn thao tác quá nhanh. Vui lòng đợi một lát rồi thử lại.',
  1000: 'Không tìm thấy người dùng này.',
  1002: 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.',
  1003: 'Email hoặc mật khẩu không đúng.',
  1004: 'Tài khoản chưa được kích hoạt. Hãy kiểm tra email để kích hoạt trước khi đăng nhập.',
  1005: 'Mật khẩu xác nhận không khớp.',
  1006: 'Email này đã được dùng cho một tài khoản khác.',
  1007: 'Vai trò không hợp lệ.',
  1008: 'Bạn không có quyền thực hiện thao tác này.',
  1009: 'Mã danh mục này đã tồn tại.',
  1010: 'Không đổi được mã vì đang có lô dùng mã này.',
  1011: 'Dữ liệu vừa bị người khác thay đổi. Hãy tải lại trang rồi thử lại.',
  1012: 'Ngày hiệu lực không hợp lệ.',
  1013: 'Không tìm thấy nhà màng này.',
  1014: 'Số chứng nhận này đã tồn tại.',
  1015: 'Không xoá được vì bản ghi đang được dữ liệu khác tham chiếu.',
  1016: 'Không tìm thấy chứng nhận này.',
  2001: 'Không tìm thấy lô dưa này.',
  2002: 'Lô chưa đủ điều kiện để kích hoạt.',
  2003: 'Chỉ lô đang canh tác (đã kích hoạt) mới in được tem QR.',
  2004: 'Không tìm thấy tem QR này.',
  2005: 'Lô này đã có tem QR. Nếu cần in lại, chọn chế độ in lại.',
  2006: 'Cần ghi lý do khi tạo thêm tem QR.',
  2007: 'Khoảng số thứ tự tem không hợp lệ.',
  2008: 'Không tìm thấy đơn đóng gói của lô này.',
  2009: 'Dữ liệu lô vừa bị thay đổi. Hãy tải lại rồi thử lại.',
  2010: 'Lô không còn ở trạng thái “Nháp” nên hệ thống đã khoá dữ liệu. Chỉ lô nháp, chưa có nhật ký và chưa phân công công nhân mới xoá được.',
  2011: 'Bạn chưa được phân công vào lô này.',
  2012: 'Không tìm thấy giống dưa này.',
  2013: 'Công nhân không hợp lệ cho lô này.',
  2014: 'Cần nhập đúng 5 mẫu cho độ ngọt (Brix) và 5 mẫu cho cân nặng.',
  2015: 'Giá trị mẫu độ ngọt hoặc cân nặng không hợp lệ.',
  2016: 'Chưa đủ thời gian cách ly nên chưa thể đánh giá đạt.',
  2017: 'Lô đã kiểm định quá 3 lần nên đã bị huỷ.',
  2018: 'Trạng thái lô hiện tại không cho phép kiểm định chất lượng.',
  2019: 'Không tìm thấy phiếu kiểm định này.',
  2020: 'Cần ghi chú của quản trị viên khi duyệt kết quả kiểm định.',
  2021: 'Phiếu kiểm định này đã được thay thế hoặc đã xử lý xong.',
  2022: 'Trạng thái lô dùng để lọc không hợp lệ.',
  2023: 'Chưa ký được tem QR: thiếu khoá ký, dữ liệu neo chuỗi hoặc dữ liệu lô/tem chưa đủ.',
  2024: 'Số tem QR không khớp với số lượng trái đã khai báo của lô.',
  2025: 'Không tìm thấy phiếu xuất kho này.',
  2026: 'Trạng thái phiếu xuất kho không cho phép thao tác này.',
  2027: 'Lô không ở trạng thái có thể xuất kho.',
  2028: 'Lô chưa đạt kiểm định chất lượng trước thu hoạch nên chưa thu hoạch được.',
  2029: 'Lô không ở trạng thái có thể thu hồi.',
  3001: 'Không tìm thấy bản ghi neo dữ liệu lên chuỗi.',
  3002: 'Bản ghi neo không ở trạng thái lỗi nên không thể chạy lại.',
  4001: 'Không tìm thấy nhật ký canh tác này.',
  4002: 'Dữ liệu nhật ký không hợp lệ.',
  4003: 'Thứ tự nhật ký không hợp lệ.',
  4004: 'Nhật ký này đã được duyệt rồi.',
  4005: 'Nhật ký này đã được điều chỉnh rồi.',
  4006: 'Vai trò của công nhân không hợp lệ.',
  4007: 'Công nhân này chưa được phân công vào lô.',
  4008: 'Bạn không phải người duyệt được phân công cho nhật ký này.',
  4009: 'Không tìm thấy công việc này.',
  4010: 'Công việc này đã hoàn thành hoặc đã huỷ.',
  4011: 'Không neo được dữ liệu lên chuỗi. Vui lòng thử lại sau.',
  4012: 'Tệp rỗng, không tải lên được.',
  4013: 'Tệp vượt quá dung lượng cho phép.',
  4014: 'Định dạng tệp không được hỗ trợ.',
  4015: 'Nội dung tệp không khớp với định dạng đã khai báo.',
  4016: 'Không tìm thấy tệp đính kèm này.',
  5000: 'Hệ thống đang gặp sự cố. Vui lòng thử lại sau ít phút.',
  5001: 'Không đọc được nội dung tệp.',
  6001: 'Không tìm thấy bản ghi nhật ký này.',
}

export const describeProblem = (error: unknown, fallback = 'Thao tác thất bại.'): string => {
  const problem = error as Problem | undefined
  const code = problem?.code
  if (code != null && MESSAGES[code]) return MESSAGES[code]
  const message = problem?.message
  if (!message) return fallback
  if (/^[\x20-\x7E]+$/.test(message)) return fallback
  return message
}

/** Lỗi xoá lô có phải do dữ liệu đã bị khoá (không phải lỗi hệ thống)? */
export const isLockedProblem = (error: unknown): boolean => {
  const code = (error as Problem | undefined)?.code
  return code === 2010 || code === 1015
}
