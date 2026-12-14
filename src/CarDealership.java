import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Year;
import java.util.Vector;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Мартин Руменов Михайлов 24180048
 * Курсова работа: приложение за автокъща.
 * Работи с  таблица "cars" в MS SQL Server и позволява
 * извеждане (SELECT), добавяне (INSERT), редактиране (UPDATE)
 * и изтриване (DELETE) на автомобили.
 */
public class CarDealership {

    // Параметри за връзка с базата данни (Windows Authentication).
    // За SQL Server Authentication се заменят "integratedSecurity=true;
    // authenticationScheme=NativeAuthentication" с "user=sa;password=...".
    private static final String CONNECTION_URL =
            "jdbc:sqlserver://localhost:1433;"
            + "databaseName=CarDealership;"
            + "encrypt=true;trustServerCertificate=true;"
            + "integratedSecurity=true;authenticationScheme=NativeAuthentication;";

    private static final String[] FUELS = {
            "Бензин", "Дизел", "Газ", "Хибрид", "Електрически"
    };

    private JFrame frame;
    private JTable table;

    /** Един автомобил - един ред от таблицата. */
    private record Car(int id, String brand, String model, int year,
                       int mileage, String fuel, BigDecimal price) {
    }

    // ---------------- Графичен интерфейс ----------------

    /** Създаване на главния прозорец. */
    private void createAndShowGUI() {
        frame = new JFrame("Автокъща");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setJMenuBar(createMenuBar());

        table = new JTable();
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setPreferredScrollableViewportSize(new Dimension(750, 300));
        frame.add(new JScrollPane(table), BorderLayout.CENTER);

        refreshTable();

        frame.pack();
        frame.setLocationRelativeTo(null); // в средата на екрана
        frame.setVisible(true);
    }

    /** Създаване на менюто. */
    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("Файл");
        addMenuItem(fileMenu, "Изход", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                System.exit(0);
            }
        });
        menuBar.add(fileMenu);

        JMenu dataMenu = new JMenu("Данни");
        addMenuItem(dataMenu, "Покажи всички автомобили", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshTable();
            }
        });
        addMenuItem(dataMenu, "Добави автомобил", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                addCar();
            }
        });
        addMenuItem(dataMenu, "Редактирай избрания", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                editCar();
            }
        });
        addMenuItem(dataMenu, "Изтрий избрания", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteCar();
            }
        });
        JMenu About = new JMenu("За мен");
        addMenuItem(About, "Информация", new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Popup();
            }
        });

        menuBar.add(dataMenu);
        menuBar.add(About);
        return menuBar;
    }

    private void addMenuItem(JMenu menu, String text, ActionListener listener) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(listener);
        menu.add(item);
    }

    // ---------------- Действия от менюто ----------------
    
    public  void Popup() {
        JOptionPane.showMessageDialog(null, "Мартин Руменов Михайлов: 24180048 (гр. 199).");
         JOptionPane.showMessageDialog(null, "Тема: Приложение за автокъща.");
    }
    

    private void addCar() {
        Car car = showCarForm("Добавяне на автомобил", null);
        if (car != null) {
            insertData(car);
            refreshTable();
        }
    }

    private void editCar() {
        Car selected = getSelectedCar();
        if (selected == null) {
            return;
        }
        Car changed = showCarForm("Редактиране на автомобил", selected);
        if (changed != null) {
            updateData(changed);
            refreshTable();
        }
    }

    private void deleteCar() {
        Car selected = getSelectedCar();
        if (selected == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(frame,
                "Да изтрия ли " + selected.brand() + " " + selected.model() + "?",
                "Изтриване", JOptionPane.YES_NO_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            deleteData(selected.id());
            refreshTable();
        }
    }

    /** Връща избрания в таблицата автомобил или null, ако няма избран. */
    private Car getSelectedCar() {
        int row = table.getSelectedRow();
        if (row == -1) {
            showMessage("Първо изберете автомобил от таблицата.");
            return null;
        }
        // Ако таблицата е сортирана, номерът на екрана е различен от този в модела.
        row = table.convertRowIndexToModel(row);
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        return new Car(
                (Integer) model.getValueAt(row, 0),
                (String) model.getValueAt(row, 1),
                (String) model.getValueAt(row, 2),
                (Integer) model.getValueAt(row, 3),
                (Integer) model.getValueAt(row, 4),
                (String) model.getValueAt(row, 5),
                (BigDecimal) model.getValueAt(row, 6));
    }

    /**
     * Форма за въвеждане на данни. Ползва се и за добавяне, и за редактиране.
     * Връща попълнения автомобил или null, ако потребителят се откаже.
     */
    private Car showCarForm(String title, Car car) {
        JTextField tfBrand = new JTextField(20);
        JTextField tfModel = new JTextField(20);
        JTextField tfYear = new JTextField(20);
        JTextField tfMileage = new JTextField(20);
        JComboBox<String> cbFuel = new JComboBox<>(FUELS);
        JTextField tfPrice = new JTextField(20);

        // При редактиране полетата се попълват с досегашните стойности.
        if (car != null) {
            tfBrand.setText(car.brand());
            tfModel.setText(car.model());
            tfYear.setText(String.valueOf(car.year()));
            tfMileage.setText(String.valueOf(car.mileage()));
            cbFuel.setSelectedItem(car.fuel());
            tfPrice.setText(car.price().toString());
        }

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.add(new JLabel("Марка:"));
        form.add(tfBrand);
        form.add(new JLabel("Модел:"));
        form.add(tfModel);
        form.add(new JLabel("Година:"));
        form.add(tfYear);
        form.add(new JLabel("Пробег (км):"));
        form.add(tfMileage);
        form.add(new JLabel("Гориво:"));
        form.add(cbFuel);
        form.add(new JLabel("Цена (€):"));
        form.add(tfPrice);

        // Формата се показва отново, докато данните не станат коректни.
        while (true) {
            int answer = JOptionPane.showConfirmDialog(frame, form, title,
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                return null;
            }
            try {
                String brand = tfBrand.getText().trim();
                String model = tfModel.getText().trim();
                int year = Integer.parseInt(tfYear.getText().trim());
                int mileage = Integer.parseInt(tfMileage.getText().trim());
                BigDecimal price = new BigDecimal(tfPrice.getText().trim().replace(',', '.'))
                        .setScale(2, RoundingMode.HALF_UP);

                if (brand.isEmpty() || model.isEmpty()) {
                    showMessage("Марката и моделът са задължителни.");
                } else if (brand.length() > 50 || model.length() > 50) {
                    showMessage("Марката и моделът могат да са най-много 50 знака.");
                } else if (year < 1900 || year > Year.now().getValue()) {
                    showMessage("Годината трябва да е между 1900 и " + Year.now() + ".");
                } else if (mileage < 0) {
                    showMessage("Пробегът не може да е отрицателен.");
                } else if (price.signum() <= 0
                        || price.compareTo(new BigDecimal("99999999")) > 0) {
                    showMessage("Цената трябва да е положително число до 99999999.");
                } else {
                    int id = (car == null) ? 0 : car.id();
                    return new Car(id, brand, model, year, mileage,
                            (String) cbFuel.getSelectedItem(), price);
                }
            } catch (NumberFormatException ex) {
                showMessage("Годината и пробегът трябва да са цели числа, а цената - число.");
            }
        }
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(frame, message);
    }

    // ---------------- Работа с базата данни ----------------

    /** SELECT - прочита всички автомобили и ги показва в таблицата. */
    private void refreshTable() {
        Vector<String> columns = new Vector<>();
        columns.add("№");
        columns.add("Марка");
        columns.add("Модел");
        columns.add("Година");
        columns.add("Пробег (км)");
        columns.add("Гориво");
        columns.add("Цена (€)");

        Vector<Vector<Object>> data = new Vector<>();
        String sql = "SELECT id, brand, model, year_made, mileage, fuel, price "
                + "FROM cars ORDER BY id";

        // try-with-resources затваря връзката автоматично.
        try (Connection conn = DriverManager.getConnection(CONNECTION_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                Vector<Object> row = new Vector<>();
                row.add(rs.getInt("id"));
                row.add(rs.getString("brand"));
                row.add(rs.getString("model"));
                row.add(rs.getInt("year_made"));
                row.add(rs.getInt("mileage"));
                row.add(rs.getString("fuel"));
                row.add(rs.getBigDecimal("price"));
                data.add(row);
            }
        } catch (SQLException ex) {
            showMessage("Грешка при четене от базата:\n" + ex.getMessage());
        }

        table.setModel(new DefaultTableModel(data, columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // редактира се само от менюто
            }

            @Override
            public Class<?> getColumnClass(int column) {
                // за да се сортират числата като числа, а не като текст
                return switch (column) {
                    case 0, 3, 4 -> Integer.class;
                    case 6 -> BigDecimal.class;
                    default -> String.class;
                };
            }
        });
        table.setAutoCreateRowSorter(true); // сортиране с клик върху заглавието
    }

    /** INSERT - добавя нов автомобил. */
    private void insertData(Car car) {
        String sql = "INSERT INTO cars (brand, model, year_made, mileage, fuel, price) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DriverManager.getConnection(CONNECTION_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            setCarParameters(pstmt, car);
            pstmt.executeUpdate();
        } catch (SQLException ex) {
            showMessage("Грешка при добавяне:\n" + ex.getMessage());
        }
    }

    /** UPDATE - променя съществуващ автомобил. */
    private void updateData(Car car) {
        String sql = "UPDATE cars SET brand = ?, model = ?, year_made = ?, "
                + "mileage = ?, fuel = ?, price = ? WHERE id = ?";

        try (Connection conn = DriverManager.getConnection(CONNECTION_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            setCarParameters(pstmt, car);
            pstmt.setInt(7, car.id());
            pstmt.executeUpdate();
        } catch (SQLException ex) {
            showMessage("Грешка при редактиране:\n" + ex.getMessage());
        }
    }

    /** DELETE - изтрива автомобил по неговия номер. */
    private void deleteData(int id) {
        String sql = "DELETE FROM cars WHERE id = ?";

        try (Connection conn = DriverManager.getConnection(CONNECTION_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        } catch (SQLException ex) {
            showMessage("Грешка при изтриване:\n" + ex.getMessage());
        }
    }

    /** Попълва въпросителните (?) в INSERT и UPDATE заявките. */
    private void setCarParameters(PreparedStatement pstmt, Car car) throws SQLException {
        pstmt.setString(1, car.brand());
        pstmt.setString(2, car.model());
        pstmt.setInt(3, car.year());
        pstmt.setInt(4, car.mileage());
        pstmt.setString(5, car.fuel());
        pstmt.setBigDecimal(6, car.price());
    }

    public static void main(String[] args) {
        // Интерфейсът се създава в нишката на Swing за събития.
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new CarDealership().createAndShowGUI();
            }
        });
    }
}
