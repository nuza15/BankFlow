package bankflow.data;

/** The MySQL tables of BankFlow (also available as database/schema.sql). */
public final class Schema {
    private Schema() { }

    public static final String[] DDL = {
        "CREATE TABLE IF NOT EXISTS id_seq (name VARCHAR(16) NOT NULL PRIMARY KEY, value INT NOT NULL) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS meta (k VARCHAR(64) NOT NULL PRIMARY KEY, v VARCHAR(255) NOT NULL) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS users ("
            + "id INT NOT NULL PRIMARY KEY, role VARCHAR(16) NOT NULL, full_name VARCHAR(120) NOT NULL,"
            + "username VARCHAR(60) NOT NULL, email VARCHAR(160) NOT NULL DEFAULT '', salt VARBINARY(64) NOT NULL,"
            + "password_hash VARCHAR(128) NOT NULL, active BOOLEAN NOT NULL, UNIQUE KEY uq_users_username (username)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS projects ("
            + "id INT NOT NULL PRIMARY KEY, name VARCHAR(120) NOT NULL, description VARCHAR(500) NOT NULL DEFAULT '',"
            + "archived BOOLEAN NOT NULL, UNIQUE KEY uq_projects_name (name)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS task_types ("
            + "id INT NOT NULL PRIMARY KEY, name VARCHAR(80) NOT NULL, UNIQUE KEY uq_types_name (name)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS statuses ("
            + "id INT NOT NULL PRIMARY KEY, name VARCHAR(80) NOT NULL, is_default BOOLEAN NOT NULL, sort_order INT NOT NULL,"
            + "UNIQUE KEY uq_statuses_name (name)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS tasks ("
            + "id INT NOT NULL PRIMARY KEY, kind VARCHAR(16) NOT NULL, title VARCHAR(200) NOT NULL, description TEXT,"
            + "estimated_minutes INT NOT NULL, priority VARCHAR(8) NOT NULL, type_id INT NOT NULL, status_id INT NOT NULL,"
            + "project_id INT NULL, created_by INT NOT NULL, frequency VARCHAR(8) NULL, interval_n INT NULL,"
            + "CONSTRAINT fk_tasks_type FOREIGN KEY (type_id) REFERENCES task_types(id),"
            + "CONSTRAINT fk_tasks_status FOREIGN KEY (status_id) REFERENCES statuses(id),"
            + "CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE SET NULL,"
            + "CONSTRAINT fk_tasks_creator FOREIGN KEY (created_by) REFERENCES users(id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS task_assignees ("
            + "task_id INT NOT NULL, user_id INT NOT NULL, PRIMARY KEY (task_id, user_id),"
            + "CONSTRAINT fk_ta_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,"
            + "CONSTRAINT fk_ta_user FOREIGN KEY (user_id) REFERENCES users(id)) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS task_dates ("
            + "task_id INT NOT NULL, the_date DATE NOT NULL, is_start BOOLEAN NOT NULL, PRIMARY KEY (task_id, the_date),"
            + "CONSTRAINT fk_td_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS task_skipped ("
            + "task_id INT NOT NULL, the_date DATE NOT NULL, PRIMARY KEY (task_id, the_date),"
            + "CONSTRAINT fk_ts_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS subtasks ("
            + "id INT NOT NULL PRIMARY KEY, task_id INT NOT NULL, title VARCHAR(200) NOT NULL, completed BOOLEAN NOT NULL,"
            + "position INT NOT NULL, CONSTRAINT fk_st_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS notes ("
            + "id INT NOT NULL PRIMARY KEY, task_id INT NOT NULL, author_id INT NOT NULL, note_text TEXT NOT NULL, created_at DATETIME NOT NULL,"
            + "CONSTRAINT fk_n_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,"
            + "CONSTRAINT fk_n_author FOREIGN KEY (author_id) REFERENCES users(id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
        "CREATE TABLE IF NOT EXISTS occurrences ("
            + "task_id INT NOT NULL, the_date DATE NOT NULL, status_id INT NOT NULL, PRIMARY KEY (task_id, the_date),"
            + "CONSTRAINT fk_o_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,"
            + "CONSTRAINT fk_o_status FOREIGN KEY (status_id) REFERENCES statuses(id)) ENGINE=InnoDB",
        "CREATE TABLE IF NOT EXISTS history ("
            + "id INT NOT NULL PRIMARY KEY, task_id INT NOT NULL, user_id INT NULL, action VARCHAR(80) NOT NULL,"
            + "old_value TEXT, new_value TEXT, created_at DATETIME NOT NULL,"
            + "CONSTRAINT fk_h_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,"
            + "CONSTRAINT fk_h_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4"
    };
}
