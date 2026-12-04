# AP Computer Science A — CustomClass Part 2: Connecting Classes

**Partner assignment · 15 points · GitHub repository: `CustomClass`**

In Part 1, you designed a Java class with instance variables, constructors, and methods. Now, expand that class by creating a second class and making the first class contain an object of the second class. This is called **composition**.

## 1. Create a second class

Choose a class that logically relates to your existing class. For example: `Team` and `Player`, `School` and `Principal`, or `Spaceship` and `Alien`.

Create a separate `.java` file with the same name as your second class. The second class must have **at least one instance variable, one constructor, and one method**.

## 2. Add an instance variable that refers to your second class

In the original (base) class, add a **private** instance variable whose type is the second class. For example:

```java
private Player teamCaptain;
```

Your original class must still have **at least four private instance variables**, using **at least two different types**. Your new reference variable may count toward the four.

## 3. Write three constructors in the original class

- **No-argument constructor:** takes no parameters and gives instance variables default values.
- **All-argument constructor:** takes one parameter for **every instance variable**, including a parameter of the second class's type, and assigns the fields.
- **Partial-argument constructor:** takes **some but not all** instance variables as parameters. It must accept a parameter whose type is the second class. Set the provided fields and choose defaults for the others.

**Both parameterized constructors must assign the passed second-class object to the reference instance variable.**

Example original class:

```java
public class Team {
    private String name;
    private int wins;
    private int losses;
    private boolean active;
    private Player teamCaptain;

    public Team() {
        this.name = "Unknown";
        this.wins = 0;
        this.losses = 0;
        this.active = true;
        this.teamCaptain = null;
    }

    public Team(String name, int wins, int losses,
                boolean active, Player teamCaptain) {
        this.name = name;
        this.wins = wins;
        this.losses = losses;
        this.active = active;
        this.teamCaptain = teamCaptain;
    }

    public Team(String name, Player teamCaptain) {
        this.name = name;
        this.wins = 0;
        this.losses = 0;
        this.active = true;
        this.teamCaptain = teamCaptain;
    }

    public int getWins() { return wins; }
    public void winGame() { }
    public void loseGame() { }
    public void rename(String newName) { }
    public boolean isActive() { return active; }
}
```

Example second class (`Player.java`):

```java
public class Player {
    private String name;

    public Player(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
```

## 4. Keep five methods in your base class

Your original class must have **at least five methods** (constructors do not count). At least **one must return a value**, and at least **one must accept a parameter**. You may keep stub bodies for methods you are not implementing yet, but any non-void method needs a valid return statement.

## 5. Add `toString()` to both classes

Write a `public String toString()` method in **both** the original class and your second class. Each should return a readable description of the object's important instance variables. Do **not** print directly inside `toString()`—return a `String` instead.

Example in `Player.java`:

```java
@Override
public String toString() {
    return "Player: " + name;
}
```

Example in `Team.java`:

```java
@Override
public String toString() {
    return "Team: " + name + " | Wins: " + wins
         + " | Losses: " + losses
         + " | Captain: " + teamCaptain;
}
```

When a `Team` is printed, Java uses `Team.toString()`. In turn, concatenating `teamCaptain` uses `Player.toString()`.

## 6. Create a tester class

Write a **third** Java file named `<BaseClass>Tester.java` containing a class called `<BaseClass>Tester`. For example, if your original class is `Team`, your tester must be named `TeamTester`.

Your tester must:

1. Have a `public static void main(String[] args)` method.
2. Instantiate an object of the second class (such as a `Player`).
3. Instantiate **three separate objects of the original class**: one using the no-argument constructor, one using the all-argument constructor, and one using the partial-argument constructor. Pass an object of your second class to both parameterized constructors.
4. Print the objects with `System.out.println(objectName)` to demonstrate that your `toString()` methods produce **pretty, readable output**. Print at least one instance of each class.
5. Look at the output and confirm that the different constructors gave the objects the expected values.

Example `TeamTester.java`:

```java
public class TeamTester {
    public static void main(String[] args) {
        Player captain = new Player("Jordan");

        Team defaultTeam = new Team();
        Team fullTeam = new Team("Sharks", 12, 3, true, captain);
        Team partialTeam = new Team("Eagles", captain);

        System.out.println(captain);
        System.out.println(defaultTeam);
        System.out.println(fullTeam);
        System.out.println(partialTeam);
    }
}
```

Your output should show actual field values, not a default output such as `Team@7a81197d`.

## 7. Submit

Push **all three Java files** to the existing public GitHub repository named **`CustomClass`**. They must compile **together**. Put both partners' names in a comment at the top of the original class.

## Rubric (15 points)

| Requirement | Points |
|---|---:|
| `CustomClass` repository exists and contains at least two Java classes | 1 |
| Base class has 4 private fields spanning 2+ types | 1 |
| Base class has a private field of the second class's type | 1 |
| Base class has a no-argument constructor | 1 |
| Base class has an all-argument constructor | 1 |
| Base class has a partial-argument constructor | 1 |
| Both parameterized constructors assign the second-class object | 1 |
| Base class retains 5 methods with required parameters/return types | 1 |
| Second class has an instance variable, constructor and method | 1 |
| All Java files compile together | 1 |
| Correctly named `<BaseClass>Tester` exists | 1 |
| Tester creates instances of both classes | 1 |
| Tester calls the three original-class constructors | 1 |
| Both classes override `toString()` | 1 |
| Tester prints an object for readable output | 1 |
| **Total** | **15** |

**Autograder note:** The grader checks source structure and constructor *calls*, not the correctness or readability of the actual runtime output. Your teacher may also review the printed descriptions and constructor values manually.
