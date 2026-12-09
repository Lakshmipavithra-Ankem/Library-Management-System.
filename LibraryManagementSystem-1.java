import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/*
 * LIBRARY MANAGEMENT SYSTEM  (Core Java, console based, file handling)
 *
 * Compile : javac LibraryManagementSystem.java
 * Run     : java LibraryManagementSystem
 *
 * Default admin login  ->  ID: admin   Password: admin123
 * Data files created automatically: books.txt, members.txt, transactions.txt
 */

// ---------------------------------------------------------------
// Custom checked exception (Exception Handling)
// ---------------------------------------------------------------
class LibraryException extends Exception {
    private static final long serialVersionUID = 1L;

    public LibraryException(String message) {
        super(message);
    }
}

// ---------------------------------------------------------------
// Utility helpers (input reading, hashing, formatting)
// ---------------------------------------------------------------
class Util {
    static String readLine(Scanner sc, String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim().replace("|", "/");
    }

    static int readInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("  Invalid number. Please try again.");
            }
        }
    }

    static String hash(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return text; // SHA-256 is always present in Java; fallback never used
        }
    }

    static void line() {
        System.out.println("-----------------------------------------------------------------------------------");
    }
}

// ---------------------------------------------------------------
// Book (Encapsulation)
// ---------------------------------------------------------------
class Book {
    private String id;
    private String title;
    private String author;
    private String category;
    private int quantity;   // total copies owned
    private int available;  // copies currently on the shelf

    public Book(String id, String title, String author, String category, int quantity, int available) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.category = category;
        this.quantity = quantity;
        this.available = available;
    }

    public String getId()       { return id; }
    public String getTitle()    { return title; }
    public String getAuthor()   { return author; }
    public String getCategory() { return category; }
    public int getQuantity()    { return quantity; }
    public int getAvailable()   { return available; }

    public void setTitle(String title)       { this.title = title; }
    public void setAuthor(String author)     { this.author = author; }
    public void setCategory(String category) { this.category = category; }
    public void setQuantity(int quantity)    { this.quantity = quantity; }
    public void setAvailable(int available)  { this.available = available; }

    public String getStatus() {
        return available > 0 ? "Available" : "Not Available";
    }

    public String toFileString() {
        return id + "|" + title + "|" + author + "|" + category + "|" + quantity + "|" + available;
    }

    public static Book fromFileString(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 6) {
            throw new IllegalArgumentException("Corrupt book record");
        }
        return new Book(p[0], p[1], p[2], p[3], Integer.parseInt(p[4]), Integer.parseInt(p[5]));
    }

    public static void printHeader() {
        Util.line();
        System.out.printf("%-8s %-25s %-18s %-12s %-14s %s%n",
                "ID", "Title", "Author", "Category", "Status", "Qty(Avail/Total)");
        Util.line();
    }

    public void print() {
        System.out.printf("%-8s %-25s %-18s %-12s %-14s %d/%d%n",
                id, cut(title, 25), cut(author, 18), cut(category, 12), getStatus(), available, quantity);
    }

    private static String cut(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 2) + "..";
    }
}

// ---------------------------------------------------------------
// User hierarchy (Inheritance + Polymorphism + Abstraction)
// ---------------------------------------------------------------
abstract class User {
    protected String id;
    protected String name;
    protected String passwordHash;

    public User(String id, String name, String passwordHash) {
        this.id = id;
        this.name = name;
        this.passwordHash = passwordHash;
    }

    public String getId()           { return id; }
    public String getName()         { return name; }
    public String getPasswordHash() { return passwordHash; }

    public boolean checkPassword(String plain) {
        return passwordHash.equals(Util.hash(plain));
    }

    public abstract String getRole();

    // Each subclass shows its own menu (runtime polymorphism)
    public abstract void showMenu(Library lib, Scanner sc);
}

class Member extends User {

    public Member(String id, String name, String passwordHash) {
        super(id, name, passwordHash);
    }

    @Override
    public String getRole() {
        return "Member";
    }

    public String toFileString() {
        return id + "|" + name + "|" + passwordHash;
    }

    public static Member fromFileString(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 3) {
            throw new IllegalArgumentException("Corrupt member record");
        }
        return new Member(p[0], p[1], p[2]);
    }

    @Override
    public void showMenu(Library lib, Scanner sc) {
        boolean running = true;
        while (running) {
            System.out.println("\n========== MEMBER MENU (" + name + ") ==========");
            System.out.println("1. View All Books");
            System.out.println("2. Search Books");
            System.out.println("3. Issue a Book");
            System.out.println("4. Return a Book");
            System.out.println("5. My Borrowing Status");
            System.out.println("6. Logout");
            int ch = Util.readInt(sc, "Enter choice: ");
            try {
                switch (ch) {
                    case 1:
                        lib.displayAllBooks();
                        break;
                    case 2:
                        lib.searchMenu(sc);
                        break;
                    case 3: {
                        String bid = Util.readLine(sc, "Enter Book ID to issue: ");
                        Transaction t = lib.issueBook(id, bid);
                        System.out.println("Book issued successfully!");
                        System.out.println("Transaction ID : " + t.getTxnId());
                        System.out.println("Issue Date     : " + t.getIssueDate());
                        System.out.println("Due Date       : " + t.getDueDate());
                        break;
                    }
                    case 4: {
                        String tid = Util.readLine(sc, "Enter Transaction ID to return: ");
                        Transaction t = lib.returnBook(tid, id);
                        System.out.println("Book returned successfully! (Return record: " + t.getTxnId() + ")");
                        if (t.getFine() > 0) {
                            System.out.println("Overdue fine to pay: Rs. " + t.getFine());
                        } else {
                            System.out.println("Returned on time. No fine.");
                        }
                        break;
                    }
                    case 5:
                        lib.showMemberTransactions(id);
                        break;
                    case 6:
                        running = false;
                        System.out.println("Logged out.");
                        break;
                    default:
                        System.out.println("Invalid choice.");
                }
            } catch (LibraryException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
}

class Admin extends User {

    public Admin(String id, String name, String passwordHash) {
        super(id, name, passwordHash);
    }

    @Override
    public String getRole() {
        return "Admin";
    }

    @Override
    public void showMenu(Library lib, Scanner sc) {
        boolean running = true;
        while (running) {
            System.out.println("\n========== LIBRARIAN / ADMIN MENU ==========");
            System.out.println("1. Add Book");
            System.out.println("2. Update Book");
            System.out.println("3. Delete Book");
            System.out.println("4. View All Books");
            System.out.println("5. Search Books");
            System.out.println("6. View Currently Issued Records");
            System.out.println("7. View Member History");
            System.out.println("8. View Overdue Books / Fines");
            System.out.println("9. View All Members");
            System.out.println("10. Logout");
            int ch = Util.readInt(sc, "Enter choice: ");
            try {
                switch (ch) {
                    case 1: {
                        String bid = Util.readLine(sc, "Book ID: ");
                        String title = Util.readLine(sc, "Title: ");
                        String author = Util.readLine(sc, "Author: ");
                        String cat = Util.readLine(sc, "Category: ");
                        int qty = Util.readInt(sc, "Quantity: ");
                        lib.addBook(bid, title, author, cat, qty);
                        System.out.println("Book added successfully.");
                        break;
                    }
                    case 2: {
                        String bid = Util.readLine(sc, "Book ID to update: ");
                        System.out.println("(Press Enter to keep the existing value)");
                        String title = Util.readLine(sc, "New Title: ");
                        String author = Util.readLine(sc, "New Author: ");
                        String cat = Util.readLine(sc, "New Category: ");
                        String q = Util.readLine(sc, "New Total Quantity: ");
                        int qty = -1;
                        if (!q.isEmpty()) {
                            try {
                                qty = Integer.parseInt(q);
                            } catch (NumberFormatException e) {
                                throw new LibraryException("Quantity must be a number.");
                            }
                        }
                        lib.updateBook(bid, title, author, cat, qty);
                        System.out.println("Book updated successfully.");
                        break;
                    }
                    case 3: {
                        String bid = Util.readLine(sc, "Book ID to delete: ");
                        lib.deleteBook(bid);
                        System.out.println("Book deleted successfully.");
                        break;
                    }
                    case 4:
                        lib.displayAllBooks();
                        break;
                    case 5:
                        lib.searchMenu(sc);
                        break;
                    case 6:
                        lib.showActiveIssues();
                        break;
                    case 7: {
                        String mid = Util.readLine(sc, "Member ID: ");
                        lib.showMemberTransactions(mid);
                        break;
                    }
                    case 8:
                        lib.showOverdue();
                        break;
                    case 9:
                        lib.showMembers();
                        break;
                    case 10:
                        running = false;
                        System.out.println("Logged out.");
                        break;
                    default:
                        System.out.println("Invalid choice.");
                }
            } catch (LibraryException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
}

// ---------------------------------------------------------------
// Transaction (one record per issue; updated on return)
// ---------------------------------------------------------------
class Transaction {
    private String txnId;
    private String bookId;
    private String memberId;
    private LocalDate issueDate;
    private LocalDate dueDate;
    private LocalDate returnDate; // null while still issued
    private int fine;

    public Transaction(String txnId, String bookId, String memberId,
                       LocalDate issueDate, LocalDate dueDate, LocalDate returnDate, int fine) {
        this.txnId = txnId;
        this.bookId = bookId;
        this.memberId = memberId;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.returnDate = returnDate;
        this.fine = fine;
    }

    public String getTxnId()          { return txnId; }
    public String getBookId()         { return bookId; }
    public String getMemberId()       { return memberId; }
    public LocalDate getIssueDate()   { return issueDate; }
    public LocalDate getDueDate()     { return dueDate; }
    public LocalDate getReturnDate()  { return returnDate; }
    public int getFine()              { return fine; }

    public boolean isActive() {
        return returnDate == null;
    }

    public void markReturned(LocalDate date, int fine) {
        this.returnDate = date;
        this.fine = fine;
    }

    public String toFileString() {
        return txnId + "|" + bookId + "|" + memberId + "|" + issueDate + "|" + dueDate + "|"
                + (returnDate == null ? "-" : returnDate.toString()) + "|" + fine;
    }

    public static Transaction fromFileString(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 7) {
            throw new IllegalArgumentException("Corrupt transaction record");
        }
        LocalDate ret = p[5].equals("-") ? null : LocalDate.parse(p[5]);
        return new Transaction(p[0], p[1], p[2], LocalDate.parse(p[3]), LocalDate.parse(p[4]),
                ret, Integer.parseInt(p[6]));
    }

    public static void printHeader() {
        Util.line();
        System.out.printf("%-8s %-8s %-10s %-12s %-12s %-12s %-10s %s%n",
                "TxnID", "BookID", "MemberID", "Issued", "Due", "Returned", "Status", "Fine");
        Util.line();
    }

    public void print() {
        String status;
        int shownFine = fine;
        if (!isActive()) {
            status = "Returned";
        } else if (LocalDate.now().isAfter(dueDate)) {
            status = "OVERDUE";
            shownFine = Library.calculateFine(dueDate, LocalDate.now());
        } else {
            status = "Issued";
        }
        System.out.printf("%-8s %-8s %-10s %-12s %-12s %-12s %-10s Rs.%d%n",
                txnId, bookId, memberId, issueDate, dueDate,
                (returnDate == null ? "-" : returnDate.toString()), status, shownFine);
    }
}

// ---------------------------------------------------------------
// File handling (stores and retrieves books, members, transactions)
// ---------------------------------------------------------------
class FileManager {
    private static final String BOOK_FILE = "books.txt";
    private static final String MEMBER_FILE = "members.txt";
    private static final String TXN_FILE = "transactions.txt";

    public void loadBooks(ArrayList<Book> books) {
        for (String line : readLines(BOOK_FILE)) {
            try {
                books.add(Book.fromFileString(line));
            } catch (RuntimeException e) {
                System.out.println("Skipping bad book record: " + line);
            }
        }
    }

    public void loadMembers(HashMap<String, Member> members) {
        for (String line : readLines(MEMBER_FILE)) {
            try {
                Member m = Member.fromFileString(line);
                members.put(m.getId(), m);
            } catch (RuntimeException e) {
                System.out.println("Skipping bad member record: " + line);
            }
        }
    }

    public void loadTransactions(ArrayList<Transaction> txns) {
        for (String line : readLines(TXN_FILE)) {
            try {
                txns.add(Transaction.fromFileString(line));
            } catch (RuntimeException e) {
                System.out.println("Skipping bad transaction record: " + line);
            }
        }
    }

    public void saveBooks(ArrayList<Book> books) {
        ArrayList<String> lines = new ArrayList<>();
        for (Book b : books) {
            lines.add(b.toFileString());
        }
        writeLines(BOOK_FILE, lines);
    }

    public void saveMembers(HashMap<String, Member> members) {
        ArrayList<String> lines = new ArrayList<>();
        for (Member m : members.values()) {
            lines.add(m.toFileString());
        }
        writeLines(MEMBER_FILE, lines);
    }

    public void saveTransactions(ArrayList<Transaction> txns) {
        ArrayList<String> lines = new ArrayList<>();
        for (Transaction t : txns) {
            lines.add(t.toFileString());
        }
        writeLines(TXN_FILE, lines);
    }

    private ArrayList<String> readLines(String fileName) {
        ArrayList<String> lines = new ArrayList<>();
        File f = new File(fileName);
        if (!f.exists()) {
            return lines;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    lines.add(line);
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read " + fileName + ": " + e.getMessage());
        }
        return lines;
    }

    private void writeLines(String fileName, ArrayList<String> lines) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(fileName))) {
            for (String l : lines) {
                pw.println(l);
            }
        } catch (IOException e) {
            System.out.println("Could not write " + fileName + ": " + e.getMessage());
        }
    }
}

// ---------------------------------------------------------------
// Library: core business logic (Collections: ArrayList and HashMap)
// ---------------------------------------------------------------
class Library {
    public static final int LOAN_DAYS = 14;
    public static final int FINE_PER_DAY = 2;
    public static final int MAX_BOOKS_PER_MEMBER = 3;

    private ArrayList<Book> books = new ArrayList<>();
    private HashMap<String, Member> members = new HashMap<>();
    private ArrayList<Transaction> transactions = new ArrayList<>();
    private Admin admin = new Admin("admin", "Librarian", Util.hash("admin123"));
    private FileManager fm = new FileManager();
    private int txnCounter = 1000;

    public Library() {
        fm.loadBooks(books);
        fm.loadMembers(members);
        fm.loadTransactions(transactions);

        // continue transaction numbering after the highest existing ID
        for (Transaction t : transactions) {
            try {
                int n = Integer.parseInt(t.getTxnId().replaceAll("[^0-9]", ""));
                if (n > txnCounter) {
                    txnCounter = n;
                }
            } catch (NumberFormatException ignored) {
                // ignore malformed id
            }
        }

        if (books.isEmpty()) {
            seedBooks();
        }
    }

    private void seedBooks() {
        books.add(new Book("B101", "Java: The Complete Reference", "Herbert Schildt", "Programming", 5, 5));
        books.add(new Book("B102", "Head First Java", "Kathy Sierra", "Programming", 3, 3));
        books.add(new Book("B103", "Clean Code", "Robert C. Martin", "Programming", 2, 2));
        books.add(new Book("B104", "Wings of Fire", "A.P.J. Abdul Kalam", "Biography", 4, 4));
        books.add(new Book("B105", "The Alchemist", "Paulo Coelho", "Fiction", 3, 3));
        fm.saveBooks(books);
    }

    public static int calculateFine(LocalDate due, LocalDate returned) {
        long days = ChronoUnit.DAYS.between(due, returned);
        return days > 0 ? (int) days * FINE_PER_DAY : 0;
    }

    // ----- lookup helpers -----
    private Book findBook(String id) {
        for (Book b : books) {
            if (b.getId().equalsIgnoreCase(id)) {
                return b;
            }
        }
        return null;
    }

    private Transaction findTransaction(String txnId) {
        for (Transaction t : transactions) {
            if (t.getTxnId().equalsIgnoreCase(txnId)) {
                return t;
            }
        }
        return null;
    }

    private int activeCountOf(String memberId) {
        int c = 0;
        for (Transaction t : transactions) {
            if (t.isActive() && t.getMemberId().equals(memberId)) {
                c++;
            }
        }
        return c;
    }

    // ----- registration and login -----
    public void registerMember(String id, String name, String password) throws LibraryException {
        if (id.isEmpty() || name.isEmpty() || password.isEmpty()) {
            throw new LibraryException("ID, name and password cannot be empty.");
        }
        if (id.equalsIgnoreCase(admin.getId()) || members.containsKey(id)) {
            throw new LibraryException("This Member ID is already taken.");
        }
        if (password.length() < 4) {
            throw new LibraryException("Password must be at least 4 characters.");
        }
        members.put(id, new Member(id, name, Util.hash(password)));
        fm.saveMembers(members);
    }

    public User login(String id, String password) throws LibraryException {
        if (admin.getId().equals(id) && admin.checkPassword(password)) {
            return admin;
        }
        Member m = members.get(id);
        if (m != null && m.checkPassword(password)) {
            return m;
        }
        throw new LibraryException("Invalid ID or password.");
    }

    // ----- book management (admin) -----
    public void addBook(String id, String title, String author, String category, int qty)
            throws LibraryException {
        if (id.isEmpty() || title.isEmpty() || author.isEmpty() || category.isEmpty()) {
            throw new LibraryException("All book fields are required.");
        }
        if (qty <= 0) {
            throw new LibraryException("Quantity must be greater than zero.");
        }
        if (findBook(id) != null) {
            throw new LibraryException("A book with this ID already exists.");
        }
        books.add(new Book(id, title, author, category, qty, qty));
        fm.saveBooks(books);
    }

    // blank text = keep old value; newQty < 0 = keep old quantity
    public void updateBook(String id, String title, String author, String category, int newQty)
            throws LibraryException {
        Book b = findBook(id);
        if (b == null) {
            throw new LibraryException("Book not found.");
        }
        if (newQty >= 0) {
            int issuedCopies = b.getQuantity() - b.getAvailable();
            if (newQty < issuedCopies) {
                throw new LibraryException("Quantity cannot be less than copies currently issued ("
                        + issuedCopies + ").");
            }
            b.setQuantity(newQty);
            b.setAvailable(newQty - issuedCopies);
        }
        if (!title.isEmpty())    { b.setTitle(title); }
        if (!author.isEmpty())   { b.setAuthor(author); }
        if (!category.isEmpty()) { b.setCategory(category); }
        fm.saveBooks(books);
    }

    public void deleteBook(String id) throws LibraryException {
        Book b = findBook(id);
        if (b == null) {
            throw new LibraryException("Book not found.");
        }
        if (b.getQuantity() != b.getAvailable()) {
            throw new LibraryException("Cannot delete: some copies are currently issued.");
        }
        books.remove(b);
        fm.saveBooks(books);
    }

    // ----- viewing and searching -----
    public void displayAllBooks() {
        if (books.isEmpty()) {
            System.out.println("No books in the library.");
            return;
        }
        Book.printHeader();
        for (Book b : books) {
            b.print();
        }
        Util.line();
    }

    public void searchMenu(Scanner sc) {
        System.out.println("Search by: 1.Title  2.Author  3.Book ID  4.Category");
        int ch = Util.readInt(sc, "Enter choice: ");
        if (ch < 1 || ch > 4) {
            System.out.println("Invalid choice.");
            return;
        }
        String key = Util.readLine(sc, "Enter keyword: ").toLowerCase();
        ArrayList<Book> result = new ArrayList<>();
        for (Book b : books) {
            String field;
            switch (ch) {
                case 1:  field = b.getTitle();    break;
                case 2:  field = b.getAuthor();   break;
                case 3:  field = b.getId();       break;
                default: field = b.getCategory(); break;
            }
            if (field.toLowerCase().contains(key)) {
                result.add(b);
            }
        }
        if (result.isEmpty()) {
            System.out.println("No matching books found.");
            return;
        }
        Book.printHeader();
        for (Book b : result) {
            b.print();
        }
        Util.line();
    }

    // ----- issue and return -----
    public Transaction issueBook(String memberId, String bookId) throws LibraryException {
        Book b = findBook(bookId);
        if (b == null) {
            throw new LibraryException("Book not found.");
        }
        if (b.getAvailable() <= 0) {
            throw new LibraryException("Sorry, no copies of this book are available right now.");
        }
        if (activeCountOf(memberId) >= MAX_BOOKS_PER_MEMBER) {
            throw new LibraryException("Borrowing limit reached (" + MAX_BOOKS_PER_MEMBER
                    + " books). Return a book first.");
        }
        for (Transaction t : transactions) {
            if (t.isActive() && t.getMemberId().equals(memberId)
                    && t.getBookId().equalsIgnoreCase(b.getId())) {
                throw new LibraryException("You have already borrowed this book.");
            }
        }
        txnCounter++;
        LocalDate today = LocalDate.now();
        Transaction t = new Transaction("T" + txnCounter, b.getId(), memberId,
                today, today.plusDays(LOAN_DAYS), null, 0);
        transactions.add(t);
        b.setAvailable(b.getAvailable() - 1);
        fm.saveBooks(books);
        fm.saveTransactions(transactions);
        return t;
    }

    public Transaction returnBook(String txnId, String memberId) throws LibraryException {
        Transaction t = findTransaction(txnId);
        if (t == null || !t.getMemberId().equals(memberId)) {
            throw new LibraryException("No such transaction found for your account.");
        }
        if (!t.isActive()) {
            throw new LibraryException("This book has already been returned.");
        }
        LocalDate today = LocalDate.now();
        t.markReturned(today, calculateFine(t.getDueDate(), today));
        Book b = findBook(t.getBookId());
        if (b != null) {
            b.setAvailable(b.getAvailable() + 1);
        }
        fm.saveBooks(books);
        fm.saveTransactions(transactions);
        return t;
    }

    // ----- reports -----
    public void showMemberTransactions(String memberId) {
        ArrayList<Transaction> list = new ArrayList<>();
        for (Transaction t : transactions) {
            if (t.getMemberId().equals(memberId)) {
                list.add(t);
            }
        }
        if (list.isEmpty()) {
            System.out.println("No borrowing records found for member '" + memberId + "'.");
            return;
        }
        Transaction.printHeader();
        for (Transaction t : list) {
            t.print();
        }
        Util.line();
    }

    public void showActiveIssues() {
        boolean found = false;
        for (Transaction t : transactions) {
            if (t.isActive()) {
                if (!found) {
                    Transaction.printHeader();
                    found = true;
                }
                t.print();
            }
        }
        if (!found) {
            System.out.println("No books are currently issued.");
        } else {
            Util.line();
        }
    }

    public void showOverdue() {
        boolean found = false;
        LocalDate today = LocalDate.now();
        for (Transaction t : transactions) {
            if (t.isActive() && today.isAfter(t.getDueDate())) {
                if (!found) {
                    Transaction.printHeader();
                    found = true;
                }
                t.print();
            }
        }
        if (!found) {
            System.out.println("No overdue books. 🎉");
        } else {
            Util.line();
            System.out.println("Fine rate: Rs. " + FINE_PER_DAY + " per day after the due date.");
        }
    }

    public void showMembers() {
        if (members.isEmpty()) {
            System.out.println("No members registered yet.");
            return;
        }
        Util.line();
        System.out.printf("%-15s %-25s %s%n", "Member ID", "Name", "Active Borrowings");
        Util.line();
        for (Member m : members.values()) {
            System.out.printf("%-15s %-25s %d%n", m.getId(), m.getName(), activeCountOf(m.getId()));
        }
        Util.line();
    }
}

// ---------------------------------------------------------------
// Main class: menu-driven console interface
// ---------------------------------------------------------------
public class LibraryManagementSystem {

    public static void main(String[] args) {
        Library lib = new Library();
        Scanner sc = new Scanner(System.in);
        boolean running = true;

        System.out.println("=============================================");
        System.out.println("      LIBRARY MANAGEMENT SYSTEM (Core Java)  ");
        System.out.println("=============================================");

        while (running) {
            System.out.println("\n--------------- MAIN MENU ---------------");
            System.out.println("1. Register as Member");
            System.out.println("2. Login (Member / Admin)");
            System.out.println("3. Exit");
            int choice;
            try {
                choice = Util.readInt(sc, "Enter choice: ");
            } catch (NoSuchElementException e) {
                break; // input stream closed
            }

            try {
                switch (choice) {
                    case 1: {
                        String id = Util.readLine(sc, "Choose Member ID: ");
                        String name = Util.readLine(sc, "Full Name: ");
                        String pw = Util.readLine(sc, "Password (min 4 chars): ");
                        lib.registerMember(id, name, pw);
                        System.out.println("Registration successful! You can now log in.");
                        break;
                    }
                    case 2: {
                        String id = Util.readLine(sc, "ID: ");
                        String pw = Util.readLine(sc, "Password: ");
                        User u = lib.login(id, pw);
                        System.out.println("Welcome, " + u.getName() + " (" + u.getRole() + ")");
                        u.showMenu(lib, sc); // polymorphic call
                        break;
                    }
                    case 3:
                        running = false;
                        System.out.println("Thank you for using the Library Management System. Goodbye!");
                        break;
                    default:
                        System.out.println("Invalid choice. Please select 1-3.");
                }
            } catch (LibraryException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (NoSuchElementException e) {
                break; // input stream closed
            }
        }
        sc.close();
    }
}