import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 校园图书借阅系统——借书与还书用例的可运行实现。
 *
 * <p>本文件依据第 7 章建立的对象模型（类图）与借书、还书的顺序图编写，
 * 类与类之间的关联、消息的收发顺序与图保持一致。</p>
 *
 * <p>运行方式（JDK 11 及以上，单文件源码启动）：
 * {@code java LibraryDemo.java}</p>
 *
 * @author 软件工程课程示例
 * @version 1.0
 */
public class LibraryDemo {

    /** 演示用当前日期，便于稳定复现超期场景。 */
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

    /**
     * 程序入口：依次演示借书成功、各类业务异常与还书（含超期罚款）。
     *
     * @param args 命令行参数，未使用
     */
    public static void main(String[] args) {
        ReaderRepository readerRepository = new InMemoryReaderRepository();
        BookRepository bookRepository = new InMemoryBookRepository();
        LoanRepository loanRepository = new InMemoryLoanRepository();
        LoanService loanService = new LoanService(readerRepository, bookRepository, loanRepository);

        prepareTestData(readerRepository, bookRepository);

        System.out.println("===== 场景一：学生正常借书 =====");
        demoBorrowSuccess(loanService);

        System.out.println();
        System.out.println("===== 场景二：读者不存在 =====");
        demoReaderNotFound(loanService);

        System.out.println();
        System.out.println("===== 场景三：读者账户已冻结 =====");
        demoReaderFrozen(loanService);

        System.out.println();
        System.out.println("===== 场景四：超出借书上限 =====");
        demoBorrowLimitExceeded(loanService);

        System.out.println();
        System.out.println("===== 场景五：图书无可借副本 =====");
        demoBookNotAvailable(loanService);

        System.out.println();
        System.out.println("===== 场景六：正常还书 =====");
        demoReturnOnTime(loanService);

        System.out.println();
        System.out.println("===== 场景七：超期还书并计算罚款 =====");
        demoReturnOverdue(loanService);
    }

    /**
     * 构造演示数据：三名读者、六本图书。
     *
     * @param readerRepository 读者仓储
     * @param bookRepository   图书仓储
     */
    private static void prepareTestData(ReaderRepository readerRepository, BookRepository bookRepository) {
        readerRepository.save(new Reader("S2023001", "陈玥", ReaderType.STUDENT));
        readerRepository.save(new Reader("T2015007", "刘孟祎", ReaderType.TEACHER));

        Reader frozenReader = new Reader("A2019003", "张一鸣", ReaderType.ALUMNI);
        frozenReader.freeze();
        readerRepository.save(frozenReader);

        bookRepository.save(new Book("9787040394698", "软件工程导论（第6版）", 3));
        bookRepository.save(new Book("9787111213826", "设计模式：可复用面向对象软件的基础", 2));
        bookRepository.save(new Book("9787115546081", "深入理解计算机系统", 1));
        bookRepository.save(new Book("9787302512684", "区块链原理与技术", 4));
        bookRepository.save(new Book("9787121310828", "重构：改善既有代码的设计", 2));
        bookRepository.save(new Book("9787111602327", "算法导论", 2));
        bookRepository.save(new Book("9787115428028", "编译原理", 1));
    }

    /** 场景一：学生借书成功，打印借阅凭据。 */
    private static void demoBorrowSuccess(LoanService loanService) {
        try {
            LoanRecord record = loanService.borrow("S2023001", "9787040394698", TODAY);
            System.out.println("借书成功：" + record.summary());
        } catch (LibraryException e) {
            System.out.println("借书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景二：读者号不存在。 */
    private static void demoReaderNotFound(LoanService loanService) {
        try {
            loanService.borrow("S9999999", "9787040394698", TODAY);
            System.out.println("借书成功（不应出现）");
        } catch (LibraryException e) {
            System.out.println("借书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景三：读者账户被冻结。 */
    private static void demoReaderFrozen(LoanService loanService) {
        try {
            loanService.borrow("A2019003", "9787040394698", TODAY);
            System.out.println("借书成功（不应出现）");
        } catch (LibraryException e) {
            System.out.println("借书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景四：学生连续借满 5 本后再借第 6 本，触发上限。 */
    private static void demoBorrowLimitExceeded(LoanService loanService) {
        String[] isbns = {
            "9787111213826", "9787115546081", "9787302512684", "9787121310828", "9787111602327"
        };
        try {
            for (String isbn : isbns) {
                LoanRecord record = loanService.borrow("S2023001", isbn, TODAY);
                System.out.println("借书成功：" + record.summary());
            }
            loanService.borrow("S2023001", "9787040394698", TODAY);
            System.out.println("借书成功（不应出现）");
        } catch (LibraryException e) {
            System.out.println("借书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景五：同一本书的副本已被借空。 */
    private static void demoBookNotAvailable(LoanService loanService) {
        try {
            LoanRecord first = loanService.borrow("T2015007", "9787115428028", TODAY);
            System.out.println("借书成功：" + first.summary() + "（唯一副本已借出）");
            loanService.borrow("T2015007", "9787115428028", TODAY);
            System.out.println("借书成功（不应出现）");
        } catch (LibraryException e) {
            System.out.println("借书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景六：教师按期归还，无罚款。 */
    private static void demoReturnOnTime(LoanService loanService) {
        try {
            LoanRecord record = loanService.borrow("T2015007", "9787040394698", TODAY);
            ReturnResult result = loanService.returnBook(record.getLoanId(), TODAY.plusDays(10));
            System.out.println(result.summary());
        } catch (LibraryException e) {
            System.out.println("还书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }

    /** 场景七：校友超期归还，按天计罚款。 */
    private static void demoReturnOverdue(LoanService loanService) {
        try {
            Reader alumni = new Reader("A2020011", "李思远", ReaderType.ALUMNI);
            loanService.addReader(alumni);
            LoanRecord record = loanService.borrow("A2020011", "9787121310828", TODAY);
            ReturnResult result = loanService.returnBook(record.getLoanId(), TODAY.plusDays(20));
            System.out.println(result.summary());
        } catch (LibraryException e) {
            System.out.println("还书失败：[" + e.getCode() + "] " + e.getMessage());
        }
    }
}

/**
 * 读者类型。不同类型对应不同的借期、借书上限与逾期日罚款率。
 *
 * <p>把规则数据放在枚举里，避免在业务方法中写 if-else 分支，
 * 新增类型时只改这里，符合开闭原则。</p>
 */
enum ReaderType {

    /** 学生：借期 30 天，最多 5 本，逾期每天 0.10 元。 */
    STUDENT("学生", 30, 5, 0.10),

    /** 教师：借期 60 天，最多 10 本，逾期免罚。 */
    TEACHER("教师", 60, 10, 0.00),

    /** 校友：借期 15 天，最多 3 本，逾期每天 0.05 元。 */
    ALUMNI("校友", 15, 3, 0.05);

    private final String label;
    private final int borrowDays;
    private final int borrowLimit;
    private final double dailyFine;

    ReaderType(String label, int borrowDays, int borrowLimit, double dailyFine) {
        this.label = label;
        this.borrowDays = borrowDays;
        this.borrowLimit = borrowLimit;
        this.dailyFine = dailyFine;
    }

    /**
     * 返回类型的中文名称。
     *
     * @return 类型名称，如“学生”
     */
    public String getLabel() {
        return label;
    }

    /**
     * 返回该类型的借期天数。
     *
     * @return 借期天数
     */
    public int getBorrowDays() {
        return borrowDays;
    }

    /**
     * 返回该类型的借书上限。
     *
     * @return 可同时借阅的最大册数
     */
    public int getBorrowLimit() {
        return borrowLimit;
    }

    /**
     * 返回该类型的逾期日罚款率。
     *
     * @return 每逾期一天的罚款金额（元）
     */
    public double getDailyFine() {
        return dailyFine;
    }
}

/** 读者账户状态。 */
enum ReaderStatus {

    /** 正常，可借阅。 */
    NORMAL("正常"),

    /** 冻结，通常因欠费或违规，暂停借阅。 */
    FROZEN("已冻结");

    private final String label;

    ReaderStatus(String label) {
        this.label = label;
    }

    /**
     * 返回状态的中文名称。
     *
     * @return 状态名称
     */
    public String getLabel() {
        return label;
    }
}

/**
 * 读者（实体类）。
 *
 * <p>与类图一致：持有读者号、姓名、类型、状态，并与借阅记录是一对多关联，
 * 关联的实现方式为集合引用。</p>
 */
class Reader {

    private final String readerId;
    private final String name;
    private final ReaderType type;
    private ReaderStatus status;
    private final List<LoanRecord> loans = new ArrayList<>();

    /**
     * 创建读者。
     *
     * @param readerId 读者号，不可为空
     * @param name     姓名，不可为空
     * @param type     读者类型，不可为空
     * @throws IllegalArgumentException 任一参数为空时抛出
     */
    public Reader(String readerId, String name, ReaderType type) {
        if (readerId == null || readerId.isBlank()) {
            throw new IllegalArgumentException("读者号不能为空");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("姓名不能为空");
        }
        this.readerId = readerId;
        this.name = name;
        this.type = Objects.requireNonNull(type, "读者类型不能为空");
        this.status = ReaderStatus.NORMAL;
    }

    /**
     * 判断读者当前是否可以借书。
     *
     * @return 状态为正常时返回 true
     */
    public boolean canBorrow() {
        return status == ReaderStatus.NORMAL;
    }

    /**
     * 统计读者当前未归还的册数。
     *
     * @return 未归还册数
     */
    public int countActiveLoans() {
        int count = 0;
        for (LoanRecord record : loans) {
            if (!record.isReturned()) {
                count++;
            }
        }
        return count;
    }

    /**
     * 记录一笔新的借阅。
     *
     * @param record 借阅记录，不可为空
     */
    public void addLoan(LoanRecord record) {
        loans.add(Objects.requireNonNull(record, "借阅记录不能为空"));
    }

    /** 冻结账户，暂停借阅权限。 */
    public void freeze() {
        this.status = ReaderStatus.FROZEN;
    }

    public String getReaderId() {
        return readerId;
    }

    public String getName() {
        return name;
    }

    public ReaderType getType() {
        return type;
    }

    public ReaderStatus getStatus() {
        return status;
    }
}

/**
 * 图书（实体类）。
 *
 * <p>用总册数与可借册数两个属性描述库存，避免把“馆藏”与“可借”混为一谈。</p>
 */
class Book {

    private final String isbn;
    private final String title;
    private final int totalCopies;
    private int availableCopies;

    /**
     * 创建图书。
     *
     * @param isbn        国际标准书号，不可为空
     * @param title       书名，不可为空
     * @param totalCopies 总册数，必须大于 0
     * @throws IllegalArgumentException 参数非法时抛出
     */
    public Book(String isbn, String title, int totalCopies) {
        if (isbn == null || isbn.isBlank()) {
            throw new IllegalArgumentException("ISBN 不能为空");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("书名不能为空");
        }
        if (totalCopies <= 0) {
            throw new IllegalArgumentException("总册数必须大于 0");
        }
        this.isbn = isbn;
        this.title = title;
        this.totalCopies = totalCopies;
        this.availableCopies = totalCopies;
    }

    /**
     * 判断是否有可借副本。
     *
     * @return 可借册数大于 0 时返回 true
     */
    public boolean isAvailable() {
        return availableCopies > 0;
    }

    /**
     * 借出时扣减可借册数。
     *
     * @throws BookNotAvailableException 无可借副本时抛出
     */
    public void markBorrowed() throws BookNotAvailableException {
        if (!isAvailable()) {
            throw new BookNotAvailableException("《" + title + "》暂无可借副本");
        }
        availableCopies--;
    }

    /** 归还时恢复可借册数，并做上界保护，防止重复归还导致库存虚增。 */
    public void markReturned() {
        if (availableCopies < totalCopies) {
            availableCopies++;
        }
    }

    public String getIsbn() {
        return isbn;
    }

    public String getTitle() {
        return title;
    }

    public int getAvailableCopies() {
        return availableCopies;
    }
}

/**
 * 借阅记录（实体类）。
 *
 * <p>一条记录对应一次借书行为，保存借出日期与应还日期；
 * 应还日期在创建时一次算定并持久化，避免借期规则调整后影响历史记录。</p>
 */
class LoanRecord {

    private final String loanId;
    private final Reader reader;
    private final Book book;
    private final LocalDate borrowDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;

    /**
     * 创建借阅记录。
     *
     * @param reader     借阅读者，不可为空
     * @param book       被借图书，不可为空
     * @param borrowDate 借出日期，不可为空
     */
    public LoanRecord(Reader reader, Book book, LocalDate borrowDate) {
        this.loanId = "L" + UUID.randomUUID().toString().substring(0, 8);
        this.reader = Objects.requireNonNull(reader, "读者不能为空");
        this.book = Objects.requireNonNull(book, "图书不能为空");
        this.borrowDate = Objects.requireNonNull(borrowDate, "借出日期不能为空");
        this.dueDate = borrowDate.plusDays(reader.getType().getBorrowDays());
    }

    /**
     * 判断是否已归还。
     *
     * @return 已归还返回 true
     */
    public boolean isReturned() {
        return returnDate != null;
    }

    /**
     * 登记归还日期。
     *
     * @param date 归还日期，不可为空且不得早于借出日期
     * @throws IllegalArgumentException 日期为空或早于借出日期时抛出
     * @throws IllegalStateException    记录已归还时抛出
     */
    public void markReturned(LocalDate date) {
        if (isReturned()) {
            throw new IllegalStateException("该借阅记录已归还，不能重复登记");
        }
        if (date == null || date.isBefore(borrowDate)) {
            throw new IllegalArgumentException("归还日期不能为空且不得早于借出日期");
        }
        this.returnDate = date;
    }

    /**
     * 计算截至指定日期的逾期天数。
     *
     * @param date 计算基准日期，未归还时传当前日期
     * @return 逾期天数，未逾期返回 0
     */
    public long overdueDays(LocalDate date) {
        LocalDate end = isReturned() ? returnDate : date;
        long days = ChronoUnit.DAYS.between(dueDate, end);
        return Math.max(days, 0);
    }

    /**
     * 计算截至指定日期的应缴罚款。
     *
     * @param date 计算基准日期
     * @return 罚款金额（元），未逾期或该类型免罚时返回 0
     */
    public double fine(LocalDate date) {
        long days = overdueDays(date);
        if (days == 0) {
            return 0.0;
        }
        double amount = days * reader.getType().getDailyFine();
        return Math.round(amount * 100) / 100.0;
    }

    /**
     * 生成借阅凭据的可读文本。
     *
     * @return 包含书名、借出日期与应还日期的一行说明
     */
    public String summary() {
        return book.getTitle() + "，借出 " + borrowDate + "，应还 " + dueDate;
    }

    public String getLoanId() {
        return loanId;
    }

    public Reader getReader() {
        return reader;
    }

    public Book getBook() {
        return book;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }
}

/**
 * 还书结果（值对象）。
 *
 * <p>把“是否超期、超期几天、罚多少钱”封装成一个返回值，
 * 避免服务层用多个输出参数或修改入参来表达结果。</p>
 */
class ReturnResult {

    private final String bookTitle;
    private final long overdueDays;
    private final double fine;

    /**
     * 创建还书结果。
     *
     * @param bookTitle   书名
     * @param overdueDays 逾期天数
     * @param fine        罚款金额
     */
    public ReturnResult(String bookTitle, long overdueDays, double fine) {
        this.bookTitle = bookTitle;
        this.overdueDays = overdueDays;
        this.fine = fine;
    }

    /**
     * 生成还书结果的可读文本。
     *
     * @return 结果说明
     */
    public String summary() {
        if (overdueDays == 0) {
            return "还书成功：《" + bookTitle + "》，按期归还，无需缴费。";
        }
        return "还书成功：《" + bookTitle + "》，逾期 " + overdueDays
            + " 天，应缴罚款 " + String.format("%.2f", fine) + " 元。";
    }
}

/**
 * 业务异常基类。
 *
 * <p>所有可预期的业务失败都继承本类，并携带错误码，
 * 调用方可以按错误码给出提示或做分支处理，无需解析异常文本。</p>
 */
class LibraryException extends Exception {

    private final String code;

    /**
     * 创建业务异常。
     *
     * @param code    错误码，如 BORROW_LIMIT_EXCEEDED
     * @param message 面向用户的提示信息
     */
    public LibraryException(String code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 返回错误码。
     *
     * @return 错误码
     */
    public String getCode() {
        return code;
    }
}

/** 读者不存在。 */
class ReaderNotFoundException extends LibraryException {

    /**
     * 创建异常。
     *
     * @param readerId 未找到的读者号
     */
    public ReaderNotFoundException(String readerId) {
        super("READER_NOT_FOUND", "读者不存在：" + readerId);
    }
}

/** 图书不存在。 */
class BookNotFoundException extends LibraryException {

    /**
     * 创建异常。
     *
     * @param isbn 未找到的 ISBN
     */
    public BookNotFoundException(String isbn) {
        super("BOOK_NOT_FOUND", "图书不存在：" + isbn);
    }
}

/** 读者账户已冻结。 */
class ReaderFrozenException extends LibraryException {

    /**
     * 创建异常。
     *
     * @param reader 被冻结的读者
     */
    public ReaderFrozenException(Reader reader) {
        super("READER_FROZEN", "读者账户已冻结，暂停借阅：" + reader.getName());
    }
}

/** 超出借书上限。 */
class BorrowLimitExceededException extends LibraryException {

    /**
     * 创建异常。
     *
     * @param reader 触发上限的读者
     */
    public BorrowLimitExceededException(Reader reader) {
        super("BORROW_LIMIT_EXCEEDED",
            "已达借书上限：" + reader.getType().getLabel() + "最多可借 "
                + reader.getType().getBorrowLimit() + " 册");
    }
}

/** 图书无可借副本。 */
class BookNotAvailableException extends LibraryException {

    /**
     * 创建异常。
     *
     * @param message 提示信息
     */
    public BookNotAvailableException(String message) {
        super("BOOK_NOT_AVAILABLE", message);
    }
}

/** 读者仓储接口，隔离存储实现。 */
interface ReaderRepository {

    /**
     * 按读者号查询读者。
     *
     * @param readerId 读者号
     * @return 读者对象
     * @throws ReaderNotFoundException 读者不存在时抛出
     */
    Reader findById(String readerId) throws ReaderNotFoundException;

    /**
     * 保存或更新读者。
     *
     * @param reader 读者对象
     */
    void save(Reader reader);
}

/** 图书仓储接口，隔离存储实现。 */
interface BookRepository {

    /**
     * 按 ISBN 查询图书。
     *
     * @param isbn 国际标准书号
     * @return 图书对象
     * @throws BookNotFoundException 图书不存在时抛出
     */
    Book findByIsbn(String isbn) throws BookNotFoundException;

    /**
     * 保存或更新图书。
     *
     * @param book 图书对象
     */
    void save(Book book);
}

/** 借阅记录仓储接口。 */
interface LoanRepository {

    /**
     * 保存借阅记录。
     *
     * @param record 借阅记录
     */
    void save(LoanRecord record);

    /**
     * 按记录号查询借阅记录。
     *
     * @param loanId 借阅记录号
     * @return 借阅记录
     * @throws LibraryException 记录不存在时抛出
     */
    LoanRecord findById(String loanId) throws LibraryException;
}

/** 基于内存的读者仓储实现，仅用于演示与测试。 */
class InMemoryReaderRepository implements ReaderRepository {

    private final Map<String, Reader> storage = new HashMap<>();

    @Override
    public Reader findById(String readerId) throws ReaderNotFoundException {
        Reader reader = storage.get(readerId);
        if (reader == null) {
            throw new ReaderNotFoundException(readerId);
        }
        return reader;
    }

    @Override
    public void save(Reader reader) {
        storage.put(reader.getReaderId(), reader);
    }
}

/** 基于内存的图书仓储实现，仅用于演示与测试。 */
class InMemoryBookRepository implements BookRepository {

    private final Map<String, Book> storage = new HashMap<>();

    @Override
    public Book findByIsbn(String isbn) throws BookNotFoundException {
        Book book = storage.get(isbn);
        if (book == null) {
            throw new BookNotFoundException(isbn);
        }
        return book;
    }

    @Override
    public void save(Book book) {
        storage.put(book.getIsbn(), book);
    }
}

/** 基于内存的借阅记录仓储实现，仅用于演示与测试。 */
class InMemoryLoanRepository implements LoanRepository {

    private final Map<String, LoanRecord> storage = new HashMap<>();

    @Override
    public void save(LoanRecord record) {
        storage.put(record.getLoanId(), record);
    }

    @Override
    public LoanRecord findById(String loanId) throws LibraryException {
        LoanRecord record = storage.get(loanId);
        if (record == null) {
            throw new LibraryException("LOAN_NOT_FOUND", "借阅记录不存在：" + loanId);
        }
        return record;
    }
}

/**
 * 借阅服务（控制类）。
 *
 * <p>对应顺序图中的控制器角色：接收界面请求，按业务规则依次与读者、图书、
 * 借阅记录协作，最后返回结果。业务规则集中在此处，界面不再重复判断。</p>
 */
class LoanService {

    private final ReaderRepository readerRepository;
    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;

    /**
     * 通过构造注入三个仓储，便于替换实现与单元测试。
     *
     * @param readerRepository 读者仓储
     * @param bookRepository   图书仓储
     * @param loanRepository   借阅记录仓储
     */
    public LoanService(ReaderRepository readerRepository,
                       BookRepository bookRepository,
                       LoanRepository loanRepository) {
        this.readerRepository = Objects.requireNonNull(readerRepository, "读者仓储不能为空");
        this.bookRepository = Objects.requireNonNull(bookRepository, "图书仓储不能为空");
        this.loanRepository = Objects.requireNonNull(loanRepository, "借阅仓储不能为空");
    }

    /**
     * 登记读者，供演示与初始化使用。
     *
     * @param reader 读者对象
     */
    public void addReader(Reader reader) {
        readerRepository.save(reader);
    }

    /**
     * 借书。
     *
     * <p>与顺序图一致的协作次序：查读者 → 校验状态 → 校验上限 → 查图书 →
     * 扣减库存 → 建记录 → 记录借阅 → 保存记录。</p>
     *
     * @param readerId   读者号
     * @param isbn       图书 ISBN
     * @param borrowDate 借出日期
     * @return 新建的借阅记录
     * @throws ReaderNotFoundException      读者不存在
     * @throws ReaderFrozenException        读者账户被冻结
     * @throws BorrowLimitExceededException 超出借书上限
     * @throws BookNotFoundException        图书不存在
     * @throws BookNotAvailableException    图书无可借副本
     */
    public LoanRecord borrow(String readerId, String isbn, LocalDate borrowDate)
        throws LibraryException {

        Reader reader = readerRepository.findById(readerId);
        if (!reader.canBorrow()) {
            throw new ReaderFrozenException(reader);
        }
        if (reader.countActiveLoans() >= reader.getType().getBorrowLimit()) {
            throw new BorrowLimitExceededException(reader);
        }

        Book book = bookRepository.findByIsbn(isbn);
        book.markBorrowed();

        LoanRecord record = new LoanRecord(reader, book, borrowDate);
        reader.addLoan(record);
        loanRepository.save(record);
        return record;
    }

    /**
     * 还书。
     *
     * <p>先登记归还日期，再恢复库存，最后按逾期天数计算罚款；
     * 库存恢复放在登记成功之后，避免登记失败却已回库。</p>
     *
     * @param loanId     借阅记录号
     * @param returnDate 归还日期
     * @return 还书结果，含逾期天数与罚款金额
     * @throws LibraryException 记录不存在或记录已归还时抛出
     */
    public ReturnResult returnBook(String loanId, LocalDate returnDate) throws LibraryException {
        LoanRecord record = loanRepository.findById(loanId);
        record.markReturned(returnDate);
        record.getBook().markReturned();

        long overdueDays = record.overdueDays(returnDate);
        double fine = record.fine(returnDate);
        return new ReturnResult(record.getBook().getTitle(), overdueDays, fine);
    }
}
