import { useMemo, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import {
  Box,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  LinearProgress,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import { Edit } from '@mui/icons-material';
import { budgetApi, categoriesApi } from 'src/api';
import { CategoryType } from 'src/types/enums';
import { formatCurrency, formatDate } from 'src/utils';
import { toISODate } from 'src/utils/date';
import useToast from 'src/hooks/useToast';

type ViewMode = 'monthly' | 'yearly';

const getCurrentMonth = (): string => {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  return `${year}-${month}`;
};

const getOneYearAgoISO = (): string => {
  const now = new Date();
  return toISODate(
    new Date(now.getFullYear() - 1, now.getMonth(), now.getDate()),
  );
};

const addOneYear = (dateStr: string): string => {
  const date = new Date(dateStr);
  const result = new Date(
    date.getFullYear() + 1,
    date.getMonth(),
    date.getDate(),
  );
  // Subtract 1 day so range is exactly 1 year (e.g. Feb 1 2025 -> Jan 31 2026)
  result.setDate(result.getDate() - 1);
  return toISODate(result);
};

const getMonthStartEnd = (
  monthStr: string,
): { startDate: string; endDate: string } => {
  const [year, month] = monthStr.split('-').map(Number);
  const startDate = toISODate(new Date(year, month - 1, 1));
  const endDate = toISODate(new Date(year, month, 0)); // last day of month
  return { startDate, endDate };
};

const formatMonthLabel = (monthStr: string): string => {
  const [year, month] = monthStr.split('-').map(Number);
  const date = new Date(year, month - 1, 1);
  return new Intl.DateTimeFormat('en-IN', {
    year: 'numeric',
    month: 'long',
  }).format(date);
};

export const BudgetPage = () => {
  const queryClient = useQueryClient();
  const { addSuccessToast, addErrorToast } = useToast();

  const [viewMode, setViewMode] = useState<ViewMode>('monthly');
  const [selectedMonth, setSelectedMonth] = useState<string>(getCurrentMonth());
  const [selectedStartDate, setSelectedStartDate] =
    useState<string>(getOneYearAgoISO());

  const [editDialogOpen, setEditDialogOpen] = useState(false);
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | null>(
    null,
  );
  const [budgetAmount, setBudgetAmount] = useState<string>('');

  const { startDate, endDate } = useMemo(() => {
    if (viewMode === 'monthly') {
      return getMonthStartEnd(selectedMonth);
    }
    return {
      startDate: selectedStartDate,
      endDate: addOneYear(selectedStartDate),
    };
  }, [viewMode, selectedMonth, selectedStartDate]);

  const { data: budgetComparison, isLoading: isLoadingComparison } = useQuery({
    queryKey: ['budgetComparison', startDate, endDate],
    queryFn: () => budgetApi.getComparisonByDateRange(startDate, endDate),
  });

  const { data: totalBudget, isLoading: isLoadingTotal } = useQuery({
    queryKey: ['totalBudget'],
    queryFn: budgetApi.getTotal,
  });

  const { data: expenseCategories } = useQuery({
    queryKey: ['categories', 'byType', CategoryType.EXPENSE],
    queryFn: () => categoriesApi.getByType(CategoryType.EXPENSE),
  });

  const updateBudgetMutation = useMutation({
    mutationFn: ({
      categoryId,
      amount,
    }: {
      categoryId: number;
      amount: number;
    }) => budgetApi.updateByCategory(categoryId, amount),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['budgetComparison'] });
      queryClient.invalidateQueries({ queryKey: ['totalBudget'] });
      queryClient.invalidateQueries({ queryKey: ['budgetAllocations'] });
      addSuccessToast('Budget updated successfully');
      setEditDialogOpen(false);
    },
    onError: () => {
      addErrorToast('Failed to update budget');
    },
  });

  const isYearly = viewMode === 'yearly';
  const budgetMultiplier = isYearly ? 12 : 1;

  const displayData = useMemo(() => {
    return budgetComparison?.map((item) => {
      const adjustedBudget = item.budgetedAmount * budgetMultiplier;
      const adjustedRemaining = adjustedBudget - item.actualSpent;
      const adjustedPercentage =
        adjustedBudget > 0 ? (item.actualSpent / adjustedBudget) * 100 : 0;
      return {
        ...item,
        budgetedAmount: adjustedBudget,
        remaining: adjustedRemaining,
        percentageUsed: adjustedPercentage,
      };
    });
  }, [budgetComparison, budgetMultiplier]);

  const handleEdit = (categoryId: number, currentAmount: number) => {
    setSelectedCategoryId(categoryId);
    // Always show the monthly budget amount in the edit dialog
    const monthlyAmount = isYearly ? currentAmount / 12 : currentAmount;
    setBudgetAmount(monthlyAmount.toString());
    setEditDialogOpen(true);
  };

  const handleSave = () => {
    if (selectedCategoryId && budgetAmount) {
      updateBudgetMutation.mutate({
        categoryId: selectedCategoryId,
        amount: parseFloat(budgetAmount),
      });
    }
  };

  if (isLoadingComparison || isLoadingTotal) {
    return (
      <Box display="flex" justifyContent="center" mt={4}>
        <CircularProgress />
      </Box>
    );
  }

  const displayTotalBudget = (totalBudget || 0) * budgetMultiplier;
  const totalActual =
    displayData?.reduce((sum, item) => sum + item.actualSpent, 0) || 0;

  const sectionHeader =
    viewMode === 'monthly'
      ? `Budget vs Actual (${formatMonthLabel(selectedMonth)})`
      : `Budget vs Actual (${formatDate(startDate)} - ${formatDate(endDate)})`;

  return (
    <Box>
      <Typography variant="h4" mb={3}>
        Budget Management
      </Typography>

      {/* Monthly / Yearly Tabs */}
      <Box display="flex" alignItems="center" gap={3} mb={3}>
        <Tabs
          value={viewMode}
          onChange={(_, newValue: ViewMode) => setViewMode(newValue)}
        >
          <Tab label="Monthly" value="monthly" />
          <Tab label="Yearly" value="yearly" />
        </Tabs>

        {viewMode === 'monthly' && (
          <TextField
            type="month"
            size="small"
            value={selectedMonth}
            onChange={(e) => setSelectedMonth(e.target.value)}
            sx={{ width: 200 }}
          />
        )}

        {viewMode === 'yearly' && (
          <Box display="flex" alignItems="center" gap={2}>
            <TextField
              type="date"
              size="small"
              label="Start Date"
              value={selectedStartDate}
              onChange={(e) => setSelectedStartDate(e.target.value)}
              slotProps={{ inputLabel: { shrink: true } }}
              sx={{ width: 200 }}
            />
            <Typography variant="body2" color="textSecondary">
              to {formatDate(addOneYear(selectedStartDate))}
            </Typography>
          </Box>
        )}
      </Box>

      {/* Summary Cards */}
      <Box display="flex" gap={3} mb={4}>
        <Card sx={{ flex: 1 }}>
          <CardContent>
            <Typography color="textSecondary" gutterBottom>
              Total Budget
            </Typography>
            <Typography variant="h5">
              {formatCurrency(displayTotalBudget)}
            </Typography>
          </CardContent>
        </Card>

        <Card sx={{ flex: 1 }}>
          <CardContent>
            <Typography color="textSecondary" gutterBottom>
              Total Spent
            </Typography>
            <Typography variant="h5">{formatCurrency(totalActual)}</Typography>
          </CardContent>
        </Card>

        <Card sx={{ flex: 1 }}>
          <CardContent>
            <Typography color="textSecondary" gutterBottom>
              Remaining
            </Typography>
            <Typography
              variant="h5"
              color={
                totalActual > displayTotalBudget ? 'error' : 'success'
              }
            >
              {formatCurrency(displayTotalBudget - totalActual)}
            </Typography>
          </CardContent>
        </Card>
      </Box>

      {/* Budget Comparison Table */}
      <Card>
        <CardContent>
          <Typography variant="h6" gutterBottom>
            {sectionHeader}
          </Typography>

          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell>Category</TableCell>
                  <TableCell align="right">Budgeted</TableCell>
                  <TableCell align="right">Spent</TableCell>
                  <TableCell align="right">Remaining</TableCell>
                  <TableCell>Progress</TableCell>
                  <TableCell align="center">Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {displayData?.map((item) => {
                  const isOverBudget = item.percentageUsed > 100;
                  const progressColor = isOverBudget
                    ? 'error'
                    : item.percentageUsed > 80
                      ? 'warning'
                      : 'primary';

                  return (
                    <TableRow key={item.categoryId}>
                      <TableCell>{item.categoryName}</TableCell>
                      <TableCell align="right">
                        {formatCurrency(item.budgetedAmount)}
                      </TableCell>
                      <TableCell align="right">
                        {formatCurrency(item.actualSpent)}
                      </TableCell>
                      <TableCell
                        align="right"
                        sx={{
                          color: isOverBudget
                            ? 'error.main'
                            : 'success.main',
                        }}
                      >
                        {formatCurrency(item.remaining)}
                      </TableCell>
                      <TableCell>
                        <Box display="flex" alignItems="center" gap={1}>
                          <Box sx={{ flex: 1 }}>
                            <LinearProgress
                              variant="determinate"
                              value={Math.min(item.percentageUsed, 100)}
                              color={progressColor}
                            />
                          </Box>
                          <Typography variant="caption">
                            {item.percentageUsed.toFixed(0)}%
                          </Typography>
                        </Box>
                      </TableCell>
                      <TableCell align="center">
                        <IconButton
                          size="small"
                          onClick={() =>
                            handleEdit(item.categoryId, item.budgetedAmount)
                          }
                        >
                          <Edit />
                        </IconButton>
                      </TableCell>
                    </TableRow>
                  );
                })}

                {/* Show categories without budget */}
                {expenseCategories
                  ?.filter(
                    (cat) =>
                      !displayData?.some((b) => b.categoryId === cat.id),
                  )
                  .map((cat) => (
                    <TableRow key={cat.id}>
                      <TableCell>{cat.name}</TableCell>
                      <TableCell align="right" colSpan={4}>
                        <Typography color="textSecondary" variant="body2">
                          No budget set
                        </Typography>
                      </TableCell>
                      <TableCell align="center">
                        <Button
                          size="small"
                          variant="outlined"
                          onClick={() => handleEdit(cat.id, 0)}
                        >
                          Set Budget
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
              </TableBody>
            </Table>
          </TableContainer>

          {displayData?.length === 0 && (
            <Box textAlign="center" py={4}>
              <Typography color="textSecondary">
                No budget allocations found
              </Typography>
            </Box>
          )}
        </CardContent>
      </Card>

      {/* Edit Dialog */}
      <Dialog open={editDialogOpen} onClose={() => setEditDialogOpen(false)}>
        <DialogTitle>Update Budget Allocation (Monthly)</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Budget Amount"
            type="number"
            fullWidth
            value={budgetAmount}
            onChange={(e) => setBudgetAmount(e.target.value)}
            inputProps={{ step: '0.01', min: '0' }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setEditDialogOpen(false)}>Cancel</Button>
          <Button
            onClick={handleSave}
            variant="contained"
            disabled={updateBudgetMutation.isPending}
          >
            Save
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};
