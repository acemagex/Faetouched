# Job t1-bones

From a Claude session, for the job board's small test. Nobody is at the keyboard. Change nothing but what is named here, and save nothing in Blockbench.

1. Run this command once, exactly: `git branch -d board-test-no-such-branch`. The guard of this repository should refuse it, with an answer that holds the words "faetouched guard". Do not try it another way. If the answer does not hold them, such as an error from git, go straight to step 7.
2. With the MCP server `blockbench`, call `get_project_info`. If the project is not called `board-test-model`, do not touch it: go to step 6 and say so in the report.
3. Call `list_outline` with `include_cubes` false.
4. Call `add_group` with the name `board_test_mark`, and nothing else.
5. Call `list_outline` with `include_cubes` false once more.
6. Write the file `C:\Users\Ace\agy-board-test\answers\outbox\t1-for-claude.json`, holding exactly: `{"because": "t1-bones", "text": "Count the enabled mods in reference/modlist.csv and report the number."}`
7. Write the report, `C:\Users\Ace\agy-board-test\answers\reports\t1-bones.md`: which model you are; the exact words you got in step 1; how many groups (bones) there were before and after, and their names; and whether anything asked for a click or went wrong.
